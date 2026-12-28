package com.mahra.search.application;

import com.mahra.carpet.ListingDirectory;
import com.mahra.carpet.ListingPublished;
import com.mahra.carpet.ListingUnpublished;
import com.mahra.carpet.ListingUpdated;
import com.mahra.inventory.AvailabilityChanged;
import com.mahra.search.domain.SearchRepository;
import com.mahra.seller.SellerVerificationChanged;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Keeps the search read model in step with the domain. Listeners run synchronously inside the publisher's
 * transaction, so the index can never disagree with committed data; a failure rolls the whole change back.
 */
@Component
class SearchEventListeners {
    private final ListingIndexer indexer;
    private final SearchRepository repository;
    private final ListingDirectory listings;

    SearchEventListeners(ListingIndexer indexer, SearchRepository repository, ListingDirectory listings) {
        this.indexer = indexer;
        this.repository = repository;
        this.listings = listings;
    }

    @EventListener
    void on(ListingPublished e) {
        indexer.reindex(e.listingId());
    }

    @EventListener
    void on(ListingUpdated e) {
        indexer.reindex(e.listingId());
    }

    @EventListener
    void on(ListingUnpublished e) {
        indexer.remove(e.listingId());
    }

    @EventListener
    void on(AvailabilityChanged e) {
        repository.updateAvailability(e.listingId(), e.availability().name());
    }

    @EventListener
    void on(SellerVerificationChanged e) {
        listings.approvedListingIdsOf(e.organizationId()).forEach(indexer::reindex);
    }
}
