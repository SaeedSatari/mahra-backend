package com.mahra.inventory.domain;

import com.mahra.inventory.Availability;
import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Stock of one listing. Always modified while holding the row lock (see InventoryService); the invariants
 * checked here are mirrored by database constraints as a second line of defence.
 */
@Entity
@Table(name = "inventory_items")
public class InventoryItem {
    private static final int MAX_STOCK = 100_000;

    @Id
    private UUID id;
    private UUID listingId;
    @Enumerated(EnumType.STRING)
    private InventoryModel model;
    private Integer onHand;
    private int reserved;
    private int sold;
    private Integer leadTimeDays;
    private Instant createdAt;
    private Instant updatedAt;
    @Version
    private Long version;

    protected InventoryItem() {}

    public static InventoryItem create(UUID listingId, InventoryModel model, Integer quantity, Integer leadTimeDays,
                                       Instant now) {
        InventoryItem i = new InventoryItem();
        i.id = UUID.randomUUID();
        i.listingId = listingId;
        i.createdAt = now;
        i.configure(model, quantity, leadTimeDays, now);
        return i;
    }

    public UUID id() { return id; }
    public UUID listingId() { return listingId; }
    public InventoryModel model() { return model; }
    public Integer onHand() { return onHand; }
    public int reserved() { return reserved; }
    public int sold() { return sold; }
    public Integer leadTimeDays() { return leadTimeDays; }

    /** Units that can still be reserved. Made-to-order items are not limited by stock. */
    public int available() {
        return model == InventoryModel.MADE_TO_ORDER ? Integer.MAX_VALUE : onHand - reserved;
    }

    public Availability availability() {
        if (available() > 0) {
            return Availability.AVAILABLE;
        }
        if (reserved > 0) {
            return Availability.RESERVED;
        }
        return sold > 0 ? Availability.SOLD : Availability.UNAVAILABLE;
    }

    /** Seller (re)configuration. The quantity can never drop below what is currently held for buyers. */
    public void configure(InventoryModel newModel, Integer quantity, Integer newLeadTime, Instant now) {
        if (newModel == null) {
            throw validation("The inventory model is required.");
        }
        if (model != null && model != newModel && reserved > 0) {
            throw new MahraException(ErrorType.CONFLICT, "INVENTORY_HAS_RESERVATIONS",
                    "The model cannot change while buyers hold reservations.");
        }
        switch (newModel) {
            case UNIQUE -> {
                int q = quantity == null ? 1 : quantity;
                if (q < 0 || q > 1) {
                    throw validation("A unique carpet has a quantity of 0 or 1.");
                }
                requireNotBelowReserved(q);
                this.onHand = q;
                this.leadTimeDays = null;
            }
            case STOCKED -> {
                if (quantity == null || quantity < 0 || quantity > MAX_STOCK) {
                    throw validation("Stocked items need a quantity between 0 and " + MAX_STOCK + ".");
                }
                requireNotBelowReserved(quantity);
                this.onHand = quantity;
                this.leadTimeDays = null;
            }
            case MADE_TO_ORDER -> {
                if (newLeadTime == null || newLeadTime < 1 || newLeadTime > 730) {
                    throw validation("Made-to-order items need a lead time between 1 and 730 days.");
                }
                this.onHand = null;
                this.leadTimeDays = newLeadTime;
            }
        }
        this.model = newModel;
        this.updatedAt = now;
    }

    private void requireNotBelowReserved(int newOnHand) {
        if (newOnHand < reserved) {
            throw new MahraException(ErrorType.CONFLICT, "QUANTITY_BELOW_RESERVED",
                    "The quantity cannot be lower than the " + reserved + " unit(s) currently reserved.");
        }
    }

    public Reservation reserve(UUID buyerUserId, int quantity, Duration ttl, Instant now) {
        if (quantity < 1) {
            throw validation("The quantity must be at least 1.");
        }
        if (model == InventoryModel.UNIQUE && quantity != 1) {
            throw validation("A unique carpet can only be reserved once.");
        }
        if (quantity > available()) {
            throw new MahraException(ErrorType.CONFLICT, "NOT_AVAILABLE",
                    "This item is no longer available in the requested quantity.");
        }
        this.reserved += quantity;
        this.updatedAt = now;
        return Reservation.hold(id, listingId, buyerUserId, quantity, model == InventoryModel.UNIQUE,
                now.plus(ttl), now);
    }

    public void confirmSale(Reservation r, String reference, Instant now) {
        requireOwnReservation(r);
        if (r.isDue(now)) {
            throw new MahraException(ErrorType.CONFLICT, "RESERVATION_EXPIRED", "The reservation has expired.");
        }
        r.resolve(ReservationStatus.CONFIRMED, now, reference);
        this.reserved -= r.quantity();
        if (model != InventoryModel.MADE_TO_ORDER) {
            this.onHand -= r.quantity();
        }
        this.sold += r.quantity();
        this.updatedAt = now;
    }

    /** Returns held units to stock; finalStatus is RELEASED (buyer or system cancelled) or EXPIRED (timed out). */
    public void giveBack(Reservation r, ReservationStatus finalStatus, Instant now) {
        requireOwnReservation(r);
        r.resolve(finalStatus, now, null);
        this.reserved -= r.quantity();
        this.updatedAt = now;
    }

    private void requireOwnReservation(Reservation r) {
        if (!r.inventoryItemId().equals(id)) {
            throw new IllegalStateException("Reservation does not belong to this inventory item");
        }
    }

    private static MahraException validation(String message) {
        return new MahraException(ErrorType.VALIDATION, "INVALID_INVENTORY", message);
    }
}
