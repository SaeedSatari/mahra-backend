package com.mahra.inventory.domain;

import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_reservations")
public class Reservation {
    @Id
    private UUID id;
    private UUID inventoryItemId;
    private UUID listingId;
    private UUID buyerUserId;
    private int quantity;
    @Enumerated(EnumType.STRING)
    private ReservationStatus status;
    @Column(name = "is_exclusive")
    private boolean exclusive;
    private Instant expiresAt;
    private Instant createdAt;
    private Instant resolvedAt;
    private String reference;
    @Version
    private Long version;

    protected Reservation() {}

    static Reservation hold(UUID inventoryItemId, UUID listingId, UUID buyerUserId, int quantity, boolean exclusive,
                            Instant expiresAt, Instant now) {
        Reservation r = new Reservation();
        r.id = UUID.randomUUID();
        r.inventoryItemId = inventoryItemId;
        r.listingId = listingId;
        r.buyerUserId = buyerUserId;
        r.quantity = quantity;
        r.status = ReservationStatus.ACTIVE;
        r.exclusive = exclusive;
        r.expiresAt = expiresAt;
        r.createdAt = now;
        return r;
    }

    public UUID id() { return id; }
    public UUID inventoryItemId() { return inventoryItemId; }
    public UUID listingId() { return listingId; }
    public UUID buyerUserId() { return buyerUserId; }
    public int quantity() { return quantity; }
    public ReservationStatus status() { return status; }
    public Instant expiresAt() { return expiresAt; }
    public boolean isActive() { return status == ReservationStatus.ACTIVE; }
    public boolean isDue(Instant now) { return isActive() && !now.isBefore(expiresAt); }

    void resolve(ReservationStatus newStatus, Instant now, String reference) {
        if (status != ReservationStatus.ACTIVE) {
            throw new MahraException(ErrorType.CONFLICT, "RESERVATION_NOT_ACTIVE",
                    "The reservation is already " + status + ".");
        }
        this.status = newStatus;
        this.resolvedAt = now;
        this.reference = reference;
    }
}
