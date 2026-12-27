package com.mahra.carpet.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/** One declared attribute and how far it has been verified. */
@Entity
@Table(name = "listing_claims")
public class ListingClaim {
    @Id
    private UUID id;
    @Enumerated(EnumType.STRING)
    private ClaimAttribute attribute;
    @Enumerated(EnumType.STRING)
    private ClaimStatus status;
    private Instant declaredAt;
    private UUID verifiedByUserId;
    private Instant verifiedAt;
    private UUID evidenceMediaId;
    private String note;
    @Version
    private Long version;

    protected ListingClaim() {}

    static ListingClaim declared(ClaimAttribute attribute, Instant now) {
        ListingClaim c = new ListingClaim();
        c.id = UUID.randomUUID();
        c.attribute = attribute;
        c.declare(now);
        return c;
    }

    /** (Re)declaration by the seller wipes any earlier verification: the value may have changed. */
    void declare(Instant now) {
        this.status = ClaimStatus.SELLER_DECLARED;
        this.declaredAt = now;
        this.verifiedByUserId = null;
        this.verifiedAt = null;
        this.evidenceMediaId = null;
        this.note = null;
    }

    void verify(ClaimStatus newStatus, UUID verifierId, String note, Instant now) {
        this.status = newStatus;
        if (newStatus == ClaimStatus.SELLER_DECLARED) {
            this.verifiedByUserId = null;
            this.verifiedAt = null;
        } else {
            this.verifiedByUserId = verifierId;
            this.verifiedAt = now;
        }
        this.note = note;
    }

    void setEvidence(UUID mediaId) {
        this.evidenceMediaId = mediaId;
    }

    void clearEvidence() {
        this.evidenceMediaId = null;
    }

    public ClaimAttribute attribute() { return attribute; }
    public ClaimStatus status() { return status; }
    public Instant verifiedAt() { return verifiedAt; }
    public UUID evidenceMediaId() { return evidenceMediaId; }
    public String note() { return note; }
}
