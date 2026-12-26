package com.mahra.identity.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/** A single refresh token (stored hashed). Tokens of one login session share a family id. */
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {
    @Id
    private UUID id;
    private UUID userId;
    private UUID familyId;
    private String tokenHash;
    private Instant issuedAt;
    private Instant expiresAt;
    private Instant revokedAt;
    private UUID replacedBy;
    @Version
    private Long version;

    protected RefreshToken() {}

    public static RefreshToken issue(UUID userId, UUID familyId, String tokenHash, Instant now, Instant expiresAt) {
        RefreshToken t = new RefreshToken();
        t.id = UUID.randomUUID();
        t.userId = userId;
        t.familyId = familyId;
        t.tokenHash = tokenHash;
        t.issuedAt = now;
        t.expiresAt = expiresAt;
        return t;
    }

    public UUID id() { return id; }
    public UUID userId() { return userId; }
    public UUID familyId() { return familyId; }
    public Instant issuedAt() { return issuedAt; }
    public Instant expiresAt() { return expiresAt; }
    public boolean isRevoked() { return revokedAt != null; }
    public boolean isExpired(Instant now) { return !now.isBefore(expiresAt); }

    public void rotate(UUID replacement, Instant now) {
        this.revokedAt = now;
        this.replacedBy = replacement;
    }

    public void revoke(Instant now) {
        if (revokedAt == null) {
            this.revokedAt = now;
        }
    }
}
