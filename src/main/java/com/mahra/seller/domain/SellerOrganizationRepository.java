package com.mahra.seller.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SellerOrganizationRepository {
    SellerOrganization save(SellerOrganization organization);

    Optional<SellerOrganization> findById(UUID id);

    Optional<SellerOrganization> findByOwnerUserId(UUID ownerUserId);

    List<SellerOrganization> findByIdIn(Collection<UUID> ids);
}
