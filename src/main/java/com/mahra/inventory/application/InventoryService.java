package com.mahra.inventory.application;

import com.mahra.carpet.ListingDirectory;
import com.mahra.carpet.ListingInfo;
import com.mahra.inventory.Availability;
import com.mahra.inventory.AvailabilityChanged;
import com.mahra.inventory.InventoryApi;
import com.mahra.inventory.ReservationInfo;
import com.mahra.inventory.domain.InventoryItem;
import com.mahra.inventory.domain.InventoryItemRepository;
import com.mahra.inventory.domain.InventoryModel;
import com.mahra.inventory.domain.InventoryMovement;
import com.mahra.inventory.domain.MovementRepository;
import com.mahra.inventory.domain.MovementType;
import com.mahra.inventory.domain.Reservation;
import com.mahra.inventory.domain.ReservationRepository;
import com.mahra.inventory.domain.ReservationStatus;
import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import com.mahra.shared.infrastructure.MahraProperties;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stock reservations. Concurrency rule: every change to an item happens while holding its row lock
 * (SELECT ... FOR UPDATE) and the lock is the FIRST access to the item in the transaction, so a waiting
 * transaction always sees the committed state of the one before it. No audit-log writes happen here on purpose:
 * they use a second connection and could exhaust the pool while many transactions wait for the same lock;
 * the movements table is the audit trail.
 */
@Service
@Transactional
public class InventoryService implements InventoryApi {
    private final InventoryItemRepository items;
    private final ReservationRepository reservations;
    private final MovementRepository movements;
    private final ListingDirectory listings;
    private final MahraProperties props;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    InventoryService(InventoryItemRepository items, ReservationRepository reservations, MovementRepository movements,
                     ListingDirectory listings, MahraProperties props, ApplicationEventPublisher events,
                     Clock clock) {
        this.items = items;
        this.reservations = reservations;
        this.movements = movements;
        this.listings = listings;
        this.props = props;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public ReservationInfo reserve(UUID listingId, UUID buyerUserId, int quantity) {
        ListingInfo info = listings.info(listingId).orElseThrow(InventoryService::notFound);
        if (!"APPROVED".equals(info.status())) {
            throw new MahraException(ErrorType.CONFLICT, "LISTING_NOT_AVAILABLE", "This listing is not for sale.");
        }
        ensureInventory(listingId); // existence check only: loading the item here would defeat the lock below
        InventoryItem item = items.lockByListingId(listingId).orElseThrow(InventoryService::notFound);
        Instant now = clock.instant();
        Availability before = item.availability();

        // Free anything that already timed out so the buyer is not blocked by a stale hold.
        for (Reservation stale : reservations.findDueOfItem(item.id(), now)) {
            item.giveBack(stale, ReservationStatus.EXPIRED, now);
            reservations.save(stale);
            movements.save(InventoryMovement.of(item, MovementType.EXPIRE, 0, -stale.quantity(), null, stale.id(),
                    "reservation expired", now));
        }

        var existing = reservations.findActiveByBuyerAndListing(buyerUserId, listingId);
        if (existing.isPresent()) {
            publishIfChanged(item, before);
            items.save(item);
            return toInfo(existing.get());
        }
        if (reservations.countActiveByBuyer(buyerUserId) >= props.inventory().maxActiveReservationsPerBuyer()) {
            throw new MahraException(ErrorType.TOO_MANY_REQUESTS, "TOO_MANY_RESERVATIONS",
                    "You already hold the maximum number of reservations.");
        }
        Reservation r = item.reserve(buyerUserId, quantity, props.inventory().reservationTtl(), now);
        reservations.save(r);
        movements.save(InventoryMovement.of(item, MovementType.RESERVE, 0, quantity, buyerUserId, r.id(), null, now));
        items.save(item);
        publishIfChanged(item, before);
        return toInfo(r);
    }

    @Override
    public void confirm(UUID reservationId, String reference) {
        UUID itemId = reservations.findItemIdOf(reservationId).orElseThrow(InventoryService::notFound);
        InventoryItem item = items.lockById(itemId).orElseThrow(InventoryService::notFound);
        Reservation r = reservations.findById(reservationId).orElseThrow(InventoryService::notFound);
        Instant now = clock.instant();
        Availability before = item.availability();
        item.confirmSale(r, reference, now);
        reservations.save(r);
        movements.save(InventoryMovement.of(item, MovementType.SALE, r.quantity() * -1, -r.quantity(),
                r.buyerUserId(), r.id(), reference, now));
        items.save(item);
        publishIfChanged(item, before);
    }

    @Override
    public void release(UUID reservationId) {
        settle(reservationId, ReservationStatus.RELEASED, MovementType.RELEASE, null, "released", false);
    }

    /** A buyer cancelling their own hold. Strangers get NOT_FOUND. */
    public void releaseOwned(UUID buyerUserId, UUID reservationId) {
        settle(reservationId, ReservationStatus.RELEASED, MovementType.RELEASE, buyerUserId, "released by buyer", false);
    }

    /** Called by the sweeper for one reservation; does nothing if it was settled in the meantime. */
    public void expireOne(UUID reservationId) {
        settle(reservationId, ReservationStatus.EXPIRED, MovementType.EXPIRE, null, "reservation expired", true);
    }

    @Transactional(readOnly = true)
    public List<UUID> findDueReservationIds(int limit) {
        return reservations.findDueIds(clock.instant(), limit);
    }

    private void settle(UUID reservationId, ReservationStatus finalStatus, MovementType type, UUID mustBelongTo,
                        String reason, boolean onlyIfDue) {
        UUID itemId = reservations.findItemIdOf(reservationId).orElseThrow(InventoryService::notFound);
        InventoryItem item = items.lockById(itemId).orElseThrow(InventoryService::notFound);
        Reservation r = reservations.findById(reservationId).orElseThrow(InventoryService::notFound);
        if (mustBelongTo != null && !r.buyerUserId().equals(mustBelongTo)) {
            throw notFound();
        }
        Instant now = clock.instant();
        if (onlyIfDue && !r.isDue(now)) {
            return;
        }
        if (!r.isActive()) {
            if (finalStatus == ReservationStatus.RELEASED && r.status() == ReservationStatus.RELEASED) {
                return; // releasing twice is harmless
            }
            if (onlyIfDue) {
                return;
            }
            throw new MahraException(ErrorType.CONFLICT, "RESERVATION_NOT_ACTIVE",
                    "The reservation is already " + r.status() + ".");
        }
        Availability before = item.availability();
        item.giveBack(r, finalStatus, now);
        reservations.save(r);
        movements.save(InventoryMovement.of(item, type, 0, -r.quantity(), mustBelongTo, r.id(), reason, now));
        items.save(item);
        publishIfChanged(item, before);
    }

    @Override
    public void ensureInventory(UUID listingId) {
        if (!items.existsByListingId(listingId)) {
            Instant now = clock.instant();
            InventoryItem item = items.save(InventoryItem.create(listingId, InventoryModel.UNIQUE, 1, null, now));
            movements.save(InventoryMovement.of(item, MovementType.INITIAL, 1, 0, null, null,
                    "default: one unique carpet", now));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, Availability> availabilities(Collection<UUID> listingIds) {
        Map<UUID, Availability> result = new HashMap<>();
        if (!listingIds.isEmpty()) {
            items.findByListingIdIn(listingIds).forEach(i -> result.put(i.listingId(), i.availability()));
        }
        return result;
    }

    private void publishIfChanged(InventoryItem item, Availability before) {
        Availability after = item.availability();
        if (after != before) {
            events.publishEvent(new AvailabilityChanged(item.listingId(), after));
        }
    }

    private static ReservationInfo toInfo(Reservation r) {
        return new ReservationInfo(r.id(), r.listingId(), r.buyerUserId(), r.quantity(), r.expiresAt(),
                r.status().name());
    }

    private static MahraException notFound() {
        return new MahraException(ErrorType.NOT_FOUND, "NOT_FOUND", "Resource not found.");
    }
}
