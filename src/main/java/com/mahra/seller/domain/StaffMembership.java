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
@Table(name = "staff_memberships")
public class StaffMembership {
    @Id
    private UUID id;
    private UUID organizationId;
    private UUID userId;
    @Enumerated(EnumType.STRING)
    private StaffRole staffRole;
    private Instant createdAt;
    @Version
    private Long version;

    protected StaffMembership() {}

    public static StaffMembership add(UUID organizationId, UUID userId, StaffRole role, Instant now) {
        StaffMembership m = new StaffMembership();
        m.id = UUID.randomUUID();
        m.organizationId = organizationId;
        m.userId = userId;
        m.staffRole = role;
        m.createdAt = now;
        return m;
    }

    public UUID organizationId() { return organizationId; }
    public UUID userId() { return userId; }
    public StaffRole staffRole() { return staffRole; }
}
