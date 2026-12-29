package com.mahra.inventory.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InventoryItemRepository {
    InventoryItem save(InventoryItem item);

    Optional<InventoryItem> findByListingId(UUID listingId);

    /** Existence check that does not load the entity (loading it before taking the lock would cause stale reads). */
    boolean existsByListingId(UUID listingId);

    List<InventoryItem> findByListingIdIn(Collection<UUID> listingIds);

    /** Loads with a row lock (SELECT ... FOR UPDATE). Must be the first access to the item in the transaction. */
    Optional<InventoryItem> lockByListingId(UUID listingId);

    Optional<InventoryItem> lockById(UUID itemId);
}
