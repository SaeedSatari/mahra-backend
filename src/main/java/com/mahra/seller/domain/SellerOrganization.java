package com.mahra.seller.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "seller_organizations")
public class SellerOrganization {
    @Id
    private UUID id;
    private UUID ownerUserId;
    @Enumerated(EnumType.STRING)
    private SellerType type;
    private String legalName;
    private String displayName;
    @Enumerated(EnumType.STRING)
    private VerificationLevel verificationLevel;
    @Enumerated(EnumType.STRING)
    private OrganizationStatus status;
    private String contactEmail;
    private String contactPhone;
    private Instant createdAt;
    private Instant updatedAt;
    @Version
    private Long version;

    protected SellerOrganization() {}

    public static SellerOrganization register(UUID ownerUserId, SellerType type, String legalName, String displayName,
                                              String contactEmail, String contactPhone, Instant now) {
        SellerOrganization o = new SellerOrganization();
        o.id = UUID.randomUUID();
        o.ownerUserId = ownerUserId;
        o.type = type;
        o.legalName = legalName;
        o.displayName = displayName;
        o.verificationLevel = VerificationLevel.UNVERIFIED;
        o.status = OrganizationStatus.ACTIVE;
        o.contactEmail = contactEmail;
        o.contactPhone = contactPhone;
        o.createdAt = now;
        o.updatedAt = now;
        return o;
    }

    public UUID id() { return id; }
    public UUID ownerUserId() { return ownerUserId; }
    public SellerType type() { return type; }
    public String legalName() { return legalName; }
    public String displayName() { return displayName; }
    public VerificationLevel verificationLevel() { return verificationLevel; }
    public OrganizationStatus status() { return status; }
    public String contactEmail() { return contactEmail; }
    public String contactPhone() { return contactPhone; }

    public void updateProfile(String legalName, String displayName, String contactEmail, String contactPhone,
                              Instant now) {
        this.legalName = legalName;
        this.displayName = displayName;
        this.contactEmail = contactEmail;
        this.contactPhone = contactPhone;
        this.updatedAt = now;
    }

    public void verify(VerificationLevel level, Instant now) {
        this.verificationLevel = level;
        this.updatedAt = now;
    }
}
