package com.mahra.identity.application;

import com.mahra.identity.domain.CodePurpose;
import com.mahra.identity.domain.OneTimeCode;
import com.mahra.identity.domain.OneTimeCodeRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Issues and verifies short-lived, attempt-limited codes. verify() must be called outside a caller transaction so
 * that failed attempts are committed even though the caller then throws; issue() joins the caller's transaction.
 */
@Service
public class OneTimeCodeService {
    static final Duration TTL = Duration.ofMinutes(10);
    static final int MAX_ATTEMPTS = 5;

    private final OneTimeCodeRepository codes;
    private final Clock clock;
    private final TransactionTemplate tx;

    OneTimeCodeService(OneTimeCodeRepository codes, Clock clock, PlatformTransactionManager tm) {
        this.codes = codes;
        this.clock = clock;
        this.tx = new TransactionTemplate(tm);
    }

    /** Creates a new code (superseding older ones) and returns the plaintext for delivery. */
    public String issue(UUID userId, CodePurpose purpose) {
        String code = Tokens.sixDigitCode();
        tx.executeWithoutResult(s ->
                codes.save(OneTimeCode.create(userId, purpose, hash(userId, purpose, code), clock.instant(), TTL)));
        return code;
    }

    /** True only if the latest unconsumed code matches; consumes it on success, counts an attempt on failure. */
    public boolean verify(UUID userId, CodePurpose purpose, String code) {
        if (code == null) {
            return false;
        }
        Boolean ok = tx.execute(s -> {
            var latest = codes.findFirstByUserIdAndPurposeOrderByCreatedAtDesc(userId, purpose).orElse(null);
            if (latest == null || !latest.isUsable(clock.instant(), MAX_ATTEMPTS)) {
                return false;
            }
            boolean match = MessageDigest.isEqual(
                    hash(userId, purpose, code.trim()).getBytes(StandardCharsets.UTF_8),
                    latest.codeHash().getBytes(StandardCharsets.UTF_8));
            if (match) {
                latest.consume(clock.instant());
            } else {
                latest.recordFailedAttempt();
            }
            codes.save(latest);
            return match;
        });
        return Boolean.TRUE.equals(ok);
    }

    private static String hash(UUID userId, CodePurpose purpose, String code) {
        return Tokens.sha256Hex(userId + ":" + purpose + ":" + code);
    }
}
