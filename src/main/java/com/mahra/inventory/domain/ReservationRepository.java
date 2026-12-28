package com.mahra.inventory.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReservationRepository {
    Reservation save(Reservation reservation);

    Optional<Reservation> findById(UUID id);

    /** Scalar lookup that does not load the entity, so the reservation can be read fresh after taking the lock. */
    Optional<UUID> findItemIdOf(UUID reservationId);

    Optional<Reservation> findActiveByBuyerAndListing(UUID buyerUserId, UUID listingId);

    List<Reservation> findDueOfItem(UUID inventoryItemId, Instant now);

    List<UUID> findDueIds(Instant now, int limit);

    long countActiveByBuyer(UUID buyerUserId);
}
