package com.mahra.identity.application;

import com.mahra.identity.domain.CodeChannel;
import com.mahra.identity.domain.CodePurpose;
import com.mahra.identity.domain.PasswordPolicy;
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
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Profile, contact verification and password reset. */
@Service
public class AccountService {
    private static final Logger log = LoggerFactory.getLogger(AccountService.class);

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final OneTimeCodeService codes;
    private final CodeSender sender;
    private final PasswordEncoder encoder;
    private final RateLimiter limiter;
    private final AuditLog audit;
    private final MahraProperties props;
    private final Clock clock;
    private final TransactionTemplate tx;

    AccountService(UserRepository users, RefreshTokenRepository refreshTokens, OneTimeCodeService codes,
                   CodeSender sender, PasswordEncoder encoder, RateLimiter limiter, AuditLog audit,
                   MahraProperties props, Clock clock, PlatformTransactionManager tm) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.codes = codes;
        this.sender = sender;
        this.encoder = encoder;
        this.limiter = limiter;
        this.audit = audit;
        this.props = props;
        this.clock = clock;
        this.tx = new TransactionTemplate(tm);
    }

    @Transactional(readOnly = true)
    public UserView profile(UUID userId) {
        return UserView.from(load(userId));
    }

    @Transactional
    public UserView rename(UUID userId, String fullName) {
        User user = load(userId);
        user.rename(fullName.trim(), clock.instant());
        return UserView.from(user);
    }

    public void requestVerification(UUID userId, CodeChannel channel) {
        throttleOtp("otp-user:" + userId);
        User user = tx.execute(s -> load(userId));
        String destination = channel == CodeChannel.EMAIL ? user.email() : user.phone();
        boolean verified = channel == CodeChannel.EMAIL ? user.emailVerified() : user.phoneVerified();
        if (destination == null) {
            throw new MahraException(ErrorType.UNPROCESSABLE, "NO_CONTACT", "No " + channel + " is registered.");
        }
        if (verified) {
            throw new MahraException(ErrorType.CONFLICT, "ALREADY_VERIFIED", "This contact is already verified.");
        }
        CodePurpose purpose = channel == CodeChannel.EMAIL ? CodePurpose.VERIFY_EMAIL : CodePurpose.VERIFY_PHONE;
        sender.send(channel, destination, purpose, codes.issue(userId, purpose));
    }

    public void confirmVerification(UUID userId, CodeChannel channel, String code) {
        CodePurpose purpose = channel == CodeChannel.EMAIL ? CodePurpose.VERIFY_EMAIL : CodePurpose.VERIFY_PHONE;
        if (!codes.verify(userId, purpose, code)) {
            throw invalidCode();
        }
        tx.executeWithoutResult(s -> {
            User user = load(userId);
            if (channel == CodeChannel.EMAIL) {
                user.markEmailVerified(clock.instant());
            } else {
                user.markPhoneVerified(clock.instant());
            }
        });
        audit.record(userId, "CONTACT_VERIFIED", "USER", userId.toString(), java.util.Map.of("channel", channel.name()));
    }

    /** Always returns normally so callers cannot learn whether an account exists. */
    public void requestPasswordReset(String identifier) {
        throttleOtp("reset-id:" + (identifier == null ? "" : identifier.trim().toLowerCase()));
        throttleOtp("reset-ip:" + ClientIp.current());
        var found = IdentifierLookup.find(users, identifier);
        if (found.isEmpty() || !found.get().isActive()) {
            return;
        }
        User user = found.get();
        boolean viaEmail = identifier.contains("@");
        try {
            String destination = viaEmail ? user.email() : user.phone();
            sender.send(viaEmail ? CodeChannel.EMAIL : CodeChannel.PHONE, destination, CodePurpose.PASSWORD_RESET,
                    codes.issue(user.id(), CodePurpose.PASSWORD_RESET));
            audit.record(user.id(), "PASSWORD_RESET_REQUESTED", "USER", user.id().toString(), null);
        } catch (RuntimeException e) {
            log.warn("Could not deliver password reset code: {}", e.getClass().getSimpleName());
        }
    }

    public void confirmPasswordReset(String identifier, String code, String newPassword) {
        throttleOtp("reset-confirm-id:" + (identifier == null ? "" : identifier.trim().toLowerCase()));
        User user = IdentifierLookup.find(users, identifier).orElse(null);
        if (user == null || !codes.verify(user.id(), CodePurpose.PASSWORD_RESET, code)) {
            throw invalidCode();
        }
        PasswordPolicy.validate(newPassword, user.email(), user.phone());
        boolean viaEmail = identifier.contains("@");
        tx.executeWithoutResult(s -> {
            User u = load(user.id());
            u.changePassword(encoder.encode(newPassword), clock.instant());
            if (viaEmail) {
                u.markEmailVerified(clock.instant());
            } else {
                u.markPhoneVerified(clock.instant());
            }
            // A password reset ends every existing session.
            refreshTokens.findByUserIdAndRevokedAtIsNull(u.id()).forEach(t -> t.revoke(clock.instant()));
        });
        audit.record(user.id(), "PASSWORD_RESET_COMPLETED", "USER", user.id().toString(), null);
    }

    private User load(UUID userId) {
        return users.findById(userId).orElseThrow(() ->
                new MahraException(ErrorType.NOT_FOUND, "USER_NOT_FOUND", "User not found."));
    }

    private void throttleOtp(String key) {
        var limits = props.security().rateLimits();
        if (!limiter.tryAcquire(key, limits.otpRequests(), limits.otpWindow())) {
            throw new MahraException(ErrorType.TOO_MANY_REQUESTS, "RATE_LIMITED",
                    "Too many attempts. Please try again later.");
        }
    }

    private static MahraException invalidCode() {
        return new MahraException(ErrorType.UNPROCESSABLE, "INVALID_CODE", "The code is invalid or has expired.");
    }
}
