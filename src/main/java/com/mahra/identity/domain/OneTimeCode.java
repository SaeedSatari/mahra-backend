package com.mahra.identity.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "one_time_codes")
public class OneTimeCode {
    @Id
    private UUID id;
    private UUID userId;
    @Enumerated(EnumType.STRING)
    private CodePurpose purpose;
    private String codeHash;
    private Instant expiresAt;
    private Instant consumedAt;
    private int attempts;
    private Instant createdAt;
    @Version
    private Long version;

    protected OneTimeCode() {}

    public static OneTimeCode create(UUID userId, CodePurpose purpose, String codeHash, Instant now, Duration ttl) {
        OneTimeCode c = new OneTimeCode();
        c.id = UUID.randomUUID();
        c.userId = userId;
        c.purpose = purpose;
        c.codeHash = codeHash;
        c.createdAt = now;
        c.expiresAt = now.plus(ttl);
        return c;
    }

    public String codeHash() { return codeHash; }

    public boolean isUsable(Instant now, int maxAttempts) {
        return consumedAt == null && now.isBefore(expiresAt) && attempts < maxAttempts;
    }

    public void recordFailedAttempt() { attempts++; }

    public void consume(Instant now) { this.consumedAt = now; }
}
