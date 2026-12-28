package com.mahra.inventory;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** The inventory module's public API (used by search now, by orders in Phase 4). */
public interface InventoryApi {

    /**
     * Holds stock for a buyer for a limited time. Idempotent per buyer and listing. Fails with CONFLICT when the
     * stock is not available. Concurrency-safe: unique carpets can never be held by two buyers.
     */
    ReservationInfo reserve(UUID listingId, UUID buyerUserId, int quantity);

    /** Turns an active reservation into a sale (stock leaves on-hand). */
    void confirm(UUID reservationId, String reference);

    void release(UUID reservationId);

    /** Creates the default record (one unique item) for a listing that has none yet. */
    void ensureInventory(UUID listingId);

    /** Listings without inventory are simply absent from the result. */
    Map<UUID, Availability> availabilities(Collection<UUID> listingIds);
}
