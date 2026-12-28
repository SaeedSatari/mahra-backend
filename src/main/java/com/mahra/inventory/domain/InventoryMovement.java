package com.mahra.inventory.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/** One immutable line of the inventory audit trail (the database rejects updates and deletes). */
@Entity
@Table(name = "inventory_movements")
public class InventoryMovement {
    @Id
    private UUID id;
    private UUID inventoryItemId;
    private UUID listingId;
    @Enumerated(EnumType.STRING)
    private MovementType type;
    private int onHandDelta;
    private int reservedDelta;
    private Integer onHandAfter;
    private int reservedAfter;
    private UUID actorUserId;
    private UUID reservationId;
    private String reason;
    private Instant createdAt;
    @Version
    private Long version;

    protected InventoryMovement() {}

    public static InventoryMovement of(InventoryItem item, MovementType type, int onHandDelta, int reservedDelta,
                                       UUID actorUserId, UUID reservationId, String reason, Instant now) {
        InventoryMovement m = new InventoryMovement();
        m.id = UUID.randomUUID();
        m.inventoryItemId = item.id();
        m.listingId = item.listingId();
        m.type = type;
        m.onHandDelta = onHandDelta;
        m.reservedDelta = reservedDelta;
        m.onHandAfter = item.onHand();
        m.reservedAfter = item.reserved();
        m.actorUserId = actorUserId;
        m.reservationId = reservationId;
        m.reason = reason;
        m.createdAt = now;
        return m;
    }

    public UUID id() { return id; }
    public MovementType type() { return type; }
    public int onHandDelta() { return onHandDelta; }
    public int reservedDelta() { return reservedDelta; }
    public Integer onHandAfter() { return onHandAfter; }
    public int reservedAfter() { return reservedAfter; }
    public UUID actorUserId() { return actorUserId; }
    public UUID reservationId() { return reservationId; }
    public String reason() { return reason; }
    public Instant createdAt() { return createdAt; }
}
