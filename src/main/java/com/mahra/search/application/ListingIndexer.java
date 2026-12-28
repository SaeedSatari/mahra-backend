package com.mahra.search.application;

import com.mahra.carpet.ListingDirectory;
import com.mahra.carpet.ListingSnapshot;
import com.mahra.inventory.Availability;
import com.mahra.inventory.InventoryApi;
import com.mahra.search.domain.IndexedListing;
import com.mahra.search.domain.PersianNormalizer;
import com.mahra.search.domain.SearchRepository;
import com.mahra.seller.SellerDirectory;
import com.mahra.seller.SellerSummary;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Projects one listing into the search read model, or removes it when it should not be searchable. */
@Component
public class ListingIndexer {
    private final ListingDirectory listings;
    private final SellerDirectory sellers;
    private final InventoryApi inventory;
    private final SearchRepository repository;

    ListingIndexer(ListingDirectory listings, SellerDirectory sellers, InventoryApi inventory,
                   SearchRepository repository) {
        this.listings = listings;
        this.sellers = sellers;
        this.inventory = inventory;
        this.repository = repository;
    }

    public void reindex(UUID listingId) {
        Optional<ListingSnapshot> found = listings.snapshot(listingId);
        if (found.isEmpty() || !"APPROVED".equals(found.get().status())) {
            repository.remove(listingId);
            return;
        }
        ListingSnapshot s = found.get();
        SellerSummary seller = sellers.summary(s.organizationId()).orElse(null);
        if (seller == null || !seller.active()) {
            repository.remove(listingId); // suspended sellers disappear from search
            return;
        }
        inventory.ensureInventory(listingId);
        Availability availability = inventory.availabilities(List.of(listingId))
                .getOrDefault(listingId, Availability.AVAILABLE);
        repository.upsert(new IndexedListing(s.id(), s.organizationId(), s.title(), s.carpetTypeCode(),
                s.regionCode(), s.city(), s.designCode(), s.pileMaterial(), s.conditionCode(), s.widthCm(),
                s.lengthCm(), s.areaM2(), s.productionYearFrom(), s.productionYearTo(), s.priceAmount(),
                s.currency(), seller.verificationLevel(), availability.name(), s.primaryMediaId(), s.publishedAt(),
                PersianNormalizer.normalize(s.searchText()), s.dominantColors(), s.secondaryColors(),
                s.verifiedClaims()));
    }

    public void remove(UUID listingId) {
        repository.remove(listingId);
    }
}
