package com.mahra.seller.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StaffMembershipRepository {
    StaffMembership save(StaffMembership membership);

    void delete(StaffMembership membership);

    List<StaffMembership> findByOrganizationId(UUID organizationId);

    List<StaffMembership> findByUserId(UUID userId);

    Optional<StaffMembership> findByOrganizationIdAndUserId(UUID organizationId, UUID userId);

    long countByUserId(UUID userId);
}
