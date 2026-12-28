package com.mahra.carpet.infrastructure;

import com.mahra.carpet.domain.CarpetListing;
import com.mahra.carpet.domain.ListingStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

interface SpringDataCarpetListingRepository extends Repository<CarpetListing, UUID> {
    CarpetListing save(CarpetListing listing);

    Optional<CarpetListing> findById(UUID id);

    List<CarpetListing> findBySellerOrganizationIdAndStatus(UUID organizationId, ListingStatus status);

    Page<CarpetListing> findByStatus(ListingStatus status, Pageable pageable);

    Page<CarpetListing> findBySellerOrganizationId(UUID organizationId, Pageable pageable);

    Page<CarpetListing> findBySellerOrganizationIdAndStatus(UUID organizationId, ListingStatus status, Pageable pageable);
}
