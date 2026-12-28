package com.mahra.inventory.infrastructure;

import com.mahra.inventory.domain.Reservation;
import com.mahra.inventory.domain.ReservationStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

interface SpringDataReservationRepository extends Repository<Reservation, UUID> {
    Reservation save(Reservation reservation);

    Optional<Reservation> findById(UUID id);

    @Query("select r.inventoryItemId from Reservation r where r.id = :id")
    Optional<UUID> findItemIdOf(@Param("id") UUID id);

    Optional<Reservation> findFirstByBuyerUserIdAndListingIdAndStatus(UUID buyerUserId, UUID listingId,
                                                                      ReservationStatus status);

    List<Reservation> findByInventoryItemIdAndStatusAndExpiresAtLessThanEqual(UUID itemId, ReservationStatus status,
                                                                              Instant now);

    @Query("select r.id from Reservation r where r.status = com.mahra.inventory.domain.ReservationStatus.ACTIVE "
            + "and r.expiresAt <= :now order by r.expiresAt asc")
    List<UUID> findDueIds(@Param("now") Instant now, Pageable pageable);

    long countByBuyerUserIdAndStatus(UUID buyerUserId, ReservationStatus status);
}
