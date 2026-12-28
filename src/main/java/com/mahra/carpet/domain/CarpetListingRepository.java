package com.mahra.carpet.domain;

import com.mahra.shared.domain.PageQuery;
import com.mahra.shared.domain.PageResult;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CarpetListingRepository {
    CarpetListing save(CarpetListing listing);

    Optional<CarpetListing> findById(UUID id);

    PageResult<CarpetListing> findByStatus(ListingStatus status, PageQuery page);

    List<UUID> findIdsByOrganizationAndStatus(UUID organizationId, ListingStatus status);

    PageResult<CarpetListing> findByOrganization(UUID organizationId, ListingStatus statusOrNull, PageQuery page);
}
