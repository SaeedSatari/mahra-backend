package com.mahra.seller.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StoreRepository {
    Store save(Store store);

    Optional<Store> findByOrganizationId(UUID organizationId);

    Optional<Store> findBySlug(String slug);

    boolean existsBySlug(String slug);

    List<Store> findByOrganizationIdIn(Collection<UUID> organizationIds);
}
