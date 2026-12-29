package com.mahra.inventory.infrastructure;

import com.mahra.inventory.domain.InventoryItem;
import com.mahra.inventory.domain.InventoryItemRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class JpaInventoryItemRepository implements InventoryItemRepository {
    private final SpringDataInventoryItemRepository jpa;

    JpaInventoryItemRepository(SpringDataInventoryItemRepository jpa) {
        this.jpa = jpa;
    }

    @Override public InventoryItem save(InventoryItem item) { return jpa.save(item); }

    @Override public Optional<InventoryItem> findByListingId(UUID listingId) { return jpa.findByListingId(listingId); }

    @Override public boolean existsByListingId(UUID listingId) { return jpa.existsByListingId(listingId); }

    @Override public List<InventoryItem> findByListingIdIn(Collection<UUID> ids) { return jpa.findByListingIdIn(ids); }

    @Override public Optional<InventoryItem> lockByListingId(UUID listingId) { return jpa.lockByListingId(listingId); }

    @Override public Optional<InventoryItem> lockById(UUID itemId) { return jpa.lockById(itemId); }
}
