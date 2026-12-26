package com.mahra.identity.application;

import com.mahra.identity.domain.CodeChannel;
import com.mahra.identity.domain.CodePurpose;
import com.mahra.identity.domain.ContactNormalizer;
import com.mahra.identity.domain.PasswordPolicy;
import com.mahra.identity.domain.RefreshToken;
import com.mahra.identity.domain.RefreshTokenRepository;
import com.mahra.identity.domain.User;
import com.mahra.identity.domain.UserRepository;
import com.mahra.shared.audit.AuditLog;
import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import com.mahra.shared.infrastructure.MahraProperties;
import com.mahra.shared.security.ClientIp;
import com.mahra.shared.security.RateLimiter;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Registration, login, refresh-token rotation with reuse detection, logout and session management. */
@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder encoder;
    private final AccessTokenIssuer accessTokens;
    private final RateLimiter limiter;
    private final AuditLog audit;
    private final OneTimeCodeService codes;
    private final CodeSender sender;
    private final MahraProperties props;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final String dummyHash;

    AuthService(UserRepository users, RefreshTokenRepository refreshTokens, PasswordEncoder encoder,
                AccessTokenIssuer accessTokens, RateLimiter limiter, AuditLog audit, OneTimeCodeService codes,
                CodeSender sender, MahraProperties props, Clock clock, PlatformTransactionManager tm) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.encoder = encoder;
        this.accessTokens = accessTokens;
        this.limiter = limiter;
        this.audit = audit;
        this.codes = codes;
        this.sender = sender;
        this.props = props;
        this.clock = clock;
        this.tx = new TransactionTemplate(tm);
        this.dummyHash = encoder.encode("not-a-real-password-" + UUID.randomUUID());
    }

    @Transactional
    public UserView register(String emailRaw, String phoneRaw, String password, String fullName) {
        var limits = props.security().rateLimits();
        throttle("register-ip:" + ClientIp.current(), limits.loginAttemptsPerIp(), limits.loginWindow());
        String email = isBlank(emailRaw) ? null : ContactNormalizer.email(emailRaw);
        String phone = isBlank(phoneRaw) ? null : ContactNormalizer.phone(phoneRaw);
        if (email == null && phone == null) {
            throw new MahraException(ErrorType.VALIDATION, "CONTACT_REQUIRED",
                    "An email address or a phone number is required.");
        }
        PasswordPolicy.validate(password, email, phone);
        if ((email != null && users.existsByEmail(email)) || (phone != null && users.existsByPhone(phone))) {
            throw new MahraException(ErrorType.CONFLICT, "ACCOUNT_EXISTS", "An account with these details already exists.");
        }
        User user = users.save(User.register(email, phone, encoder.encode(password), fullName.trim(), clock.instant()));
        audit.record(user.id(), "USER_REGISTERED", "USER", user.id().toString(), null);
        if (email != null) {
            deliver(user.id(), CodeChannel.EMAIL, email, CodePurpose.VERIFY_EMAIL);
        }
        if (phone != null) {
            deliver(user.id(), CodeChannel.PHONE, phone, CodePurpose.VERIFY_PHONE);
        }
        return UserView.from(user);
    }

    @Transactional
    public TokenPair login(String identifier, String password) {
        var limits = props.security().rateLimits();
        String normalized = identifier == null ? "" : identifier.trim().toLowerCase();
        throttle("login-id:" + normalized, limits.loginAttempts(), limits.loginWindow());
        throttle("login-ip:" + ClientIp.current(), limits.loginAttemptsPerIp(), limits.loginWindow());

        var found = IdentifierLookup.find(users, identifier);
        // Always run one hash comparison so response time does not reveal whether the account exists.
        boolean passwordOk = encoder.matches(password == null ? "" : password,
                found.map(User::passwordHash).orElse(dummyHash));
        if (found.isEmpty() || !passwordOk) {
            audit.record(found.map(User::id).orElse(null), "LOGIN_FAILED", "USER",
                    found.map(u -> u.id().toString()).orElse(null), null);
            throw new MahraException(ErrorType.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid credentials.");
        }
        User user = found.get();
        if (!user.isActive()) {
            audit.record(user.id(), "LOGIN_BLOCKED_SUSPENDED", "USER", user.id().toString(), null);
            throw new MahraException(ErrorType.FORBIDDEN, "ACCOUNT_SUSPENDED", "This account is suspended.");
        }
        TokenPair pair = issue(user, UUID.randomUUID(), null);
        audit.record(user.id(), "LOGIN_SUCCEEDED", "USER", user.id().toString(), null);
        return pair;
    }

    /**
     * Rotates a refresh token. Presenting an already-used (revoked) token is treated as theft:
     * the whole session family is revoked. That revocation must commit, so the work happens inside a
     * transaction that returns a result instead of throwing.
     */
    public TokenPair refresh(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw invalidRefresh();
        }
        String hash = Tokens.sha256Hex(rawToken);
        TokenPair pair;
        try {
            pair = tx.execute(s -> rotate(hash));
        } catch (OptimisticLockingFailureException concurrent) {
            pair = null; // two requests raced with the same token: the loser is rejected
        }
        if (pair == null) {
            throw invalidRefresh();
        }
        return pair;
    }

    private TokenPair rotate(String hash) {
        Instant now = clock.instant();
        RefreshToken token = refreshTokens.findByTokenHash(hash).orElse(null);
        if (token == null) {
            return null;
        }
        if (token.isRevoked()) {
            revokeFamily(token.familyId(), now);
            audit.record(token.userId(), "REFRESH_TOKEN_REUSE_DETECTED", "USER", token.userId().toString(), null);
            return null;
        }
        if (token.isExpired(now)) {
            return null;
        }
        User user = users.findById(token.userId()).orElse(null);
        if (user == null || !user.isActive()) {
            revokeFamily(token.familyId(), now);
            return null;
        }
        return issue(user, token.familyId(), token);
    }

    @Transactional
    public void logout(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        refreshTokens.findByTokenHash(Tokens.sha256Hex(rawToken)).ifPresent(t -> {
            revokeFamily(t.familyId(), clock.instant());
            audit.record(t.userId(), "LOGOUT", "USER", t.userId().toString(), null);
        });
    }

    @Transactional(readOnly = true)
    public List<SessionView> sessions(UUID userId) {
        Instant now = clock.instant();
        return refreshTokens.findByUserIdAndRevokedAtIsNull(userId).stream()
                .filter(t -> !t.isExpired(now))
                .map(t -> new SessionView(t.familyId(), t.issuedAt(), t.expiresAt()))
                .toList();
    }

    @Transactional
    public void revokeSession(UUID userId, UUID sessionId) {
        boolean owned = refreshTokens.findByUserIdAndRevokedAtIsNull(userId).stream()
                .anyMatch(t -> t.familyId().equals(sessionId));
        if (!owned) {
            throw new MahraException(ErrorType.NOT_FOUND, "SESSION_NOT_FOUND", "Session not found.");
        }
        revokeFamily(sessionId, clock.instant());
        audit.record(userId, "SESSION_REVOKED", "USER", userId.toString(), Map.of("sessionId", sessionId.toString()));
    }

    private TokenPair issue(User user, UUID familyId, RefreshToken previous) {
        Instant now = clock.instant();
        String raw = Tokens.randomToken();
        RefreshToken next = refreshTokens.save(RefreshToken.issue(user.id(), familyId, Tokens.sha256Hex(raw), now,
                now.plus(props.security().jwt().refreshTokenTtl())));
        if (previous != null) {
            previous.rotate(next.id(), now);
            refreshTokens.save(previous);
        }
        AccessToken access = accessTokens.issue(user.id(), user.roles());
        return new TokenPair(access.value(), raw, "Bearer", access.expiresInSeconds());
    }

    private void revokeFamily(UUID familyId, Instant now) {
        refreshTokens.findByFamilyIdAndRevokedAtIsNull(familyId).forEach(t -> t.revoke(now));
    }

    private void deliver(UUID userId, CodeChannel channel, String destination, CodePurpose purpose) {
        try {
            sender.send(channel, destination, purpose, codes.issue(userId, purpose));
        } catch (RuntimeException e) {
            log.warn("Could not deliver {} code via {}: {}", purpose, channel, e.getClass().getSimpleName());
        }
    }

    private void throttle(String key, int max, Duration window) {
        if (!limiter.tryAcquire(key, max, window)) {
            throw new MahraException(ErrorType.TOO_MANY_REQUESTS, "RATE_LIMITED",
                    "Too many attempts. Please try again later.");
        }
    }

    private static MahraException invalidRefresh() {
        return new MahraException(ErrorType.UNAUTHORIZED, "INVALID_REFRESH_TOKEN",
                "The refresh token is invalid or has expired.");
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
