package com.mahra.carpet.infrastructure;

import com.mahra.carpet.domain.CarpetListing;
import com.mahra.carpet.domain.CarpetListingRepository;
import com.mahra.carpet.domain.ListingStatus;
import com.mahra.shared.domain.PageQuery;
import com.mahra.shared.domain.PageResult;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

/** Adapter that keeps Spring Data's Pageable out of the domain. */
@Repository
class JpaCarpetListingRepository implements CarpetListingRepository {
    private final SpringDataCarpetListingRepository jpa;

    JpaCarpetListingRepository(SpringDataCarpetListingRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public CarpetListing save(CarpetListing listing) {
        return jpa.save(listing);
    }

    @Override
    public Optional<CarpetListing> findById(UUID id) {
        return jpa.findById(id);
    }

    @Override
    public PageResult<CarpetListing> findByStatus(ListingStatus status, PageQuery page) {
        String sortProperty = status == ListingStatus.APPROVED ? "publishedAt" : "createdAt";
        return toResult(jpa.findByStatus(status, pageable(page, sortProperty)), page);
    }

    @Override
    public List<UUID> findIdsByOrganizationAndStatus(UUID organizationId, ListingStatus status) {
        return jpa.findBySellerOrganizationIdAndStatus(organizationId, status).stream().map(CarpetListing::id).toList();
    }

    @Override
    public PageResult<CarpetListing> findByOrganization(UUID organizationId, ListingStatus status, PageQuery page) {
        Page<CarpetListing> result = status == null
                ? jpa.findBySellerOrganizationId(organizationId, pageable(page, "createdAt"))
                : jpa.findBySellerOrganizationIdAndStatus(organizationId, status, pageable(page, "createdAt"));
        return toResult(result, page);
    }

    private static PageRequest pageable(PageQuery page, String sortProperty) {
        return PageRequest.of(page.page(), page.size(), Sort.by(Sort.Direction.DESC, sortProperty));
    }

    private static PageResult<CarpetListing> toResult(Page<CarpetListing> p, PageQuery page) {
        return new PageResult<>(p.getContent(), p.getTotalElements(), page.page(), page.size());
    }
}
