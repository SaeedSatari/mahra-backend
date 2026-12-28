package com.mahra.search.application;

import com.mahra.carpet.ListingDirectory;
import com.mahra.search.domain.SearchRepository;
import com.mahra.shared.audit.AuditLog;
import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Featured listings and index maintenance (administrators). */
@Service
@Transactional
public class MarketplaceAdminService {
    private static final int PAGE = 100;

    private final SearchRepository repository;
    private final ListingDirectory listings;
    private final ListingIndexer indexer;
    private final AuditLog audit;
    private final Clock clock;

    MarketplaceAdminService(SearchRepository repository, ListingDirectory listings, ListingIndexer indexer,
                            AuditLog audit, Clock clock) {
        this.repository = repository;
        this.listings = listings;
        this.indexer = indexer;
        this.audit = audit;
        this.clock = clock;
    }

    public void feature(UUID adminId, UUID listingId, int position, Instant until) {
        if (!repository.isIndexed(listingId)) {
            throw new MahraException(ErrorType.UNPROCESSABLE, "LISTING_NOT_PUBLIC",
                    "Only approved listings can be featured.");
        }
        if (until != null && !until.isAfter(clock.instant())) {
            throw new MahraException(ErrorType.VALIDATION, "INVALID_DATE", "featuredUntil must be in the future.");
        }
        repository.feature(listingId, position, until, adminId, clock.instant());
        audit.record(adminId, "LISTING_FEATURED", "CARPET_LISTING", listingId.toString(), null);
    }

    public void unfeature(UUID adminId, UUID listingId) {
        if (repository.unfeature(listingId)) {
            audit.record(adminId, "LISTING_UNFEATURED", "CARPET_LISTING", listingId.toString(), null);
        }
    }

    /** Rebuilds the read model from the source tables (first deployment, or after any suspected drift). */
    public int reindexAll(UUID adminId) {
        int count = 0;
        for (int page = 0;; page++) {
            List<UUID> ids = listings.approvedListingIds(page, PAGE);
            if (ids.isEmpty()) {
                break;
            }
            ids.forEach(indexer::reindex);
            count += ids.size();
            if (ids.size() < PAGE) {
                break;
            }
        }
        audit.record(adminId, "SEARCH_REINDEXED", "SEARCH_INDEX", null, Map.of("listings", count));
        return count;
    }
}
