package com.mahra.carpet.domain;

import com.mahra.shared.domain.PageQuery;
import com.mahra.shared.domain.PageResult;
import java.util.Optional;
import java.util.UUID;

public interface CarpetListingRepository {
    CarpetListing save(CarpetListing listing);

    Optional<CarpetListing> findById(UUID id);

    PageResult<CarpetListing> findByStatus(ListingStatus status, PageQuery page);

    PageResult<CarpetListing> findByOrganization(UUID organizationId, ListingStatus statusOrNull, PageQuery page);
}
