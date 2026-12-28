package com.mahra.inventory.infrastructure;

import com.mahra.inventory.domain.Reservation;
import com.mahra.inventory.domain.ReservationRepository;
import com.mahra.inventory.domain.ReservationStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

@Repository
class JpaReservationRepository implements ReservationRepository {
    private final SpringDataReservationRepository jpa;

    JpaReservationRepository(SpringDataReservationRepository jpa) {
        this.jpa = jpa;
    }

    @Override public Reservation save(Reservation r) { return jpa.save(r); }

    @Override public Optional<Reservation> findById(UUID id) { return jpa.findById(id); }

    @Override public Optional<UUID> findItemIdOf(UUID reservationId) { return jpa.findItemIdOf(reservationId); }

    @Override
    public Optional<Reservation> findActiveByBuyerAndListing(UUID buyerUserId, UUID listingId) {
        return jpa.findFirstByBuyerUserIdAndListingIdAndStatus(buyerUserId, listingId, ReservationStatus.ACTIVE);
    }

    @Override
    public List<Reservation> findDueOfItem(UUID inventoryItemId, Instant now) {
        return jpa.findByInventoryItemIdAndStatusAndExpiresAtLessThanEqual(inventoryItemId,
                ReservationStatus.ACTIVE, now);
    }

    @Override
    public List<UUID> findDueIds(Instant now, int limit) {
        return jpa.findDueIds(now, PageRequest.of(0, limit));
    }

    @Override
    public long countActiveByBuyer(UUID buyerUserId) {
        return jpa.countByBuyerUserIdAndStatus(buyerUserId, ReservationStatus.ACTIVE);
    }
}
