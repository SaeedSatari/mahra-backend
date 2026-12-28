package com.mahra.inventory.application;

import com.mahra.inventory.Availability;
import com.mahra.inventory.domain.InventoryModel;
import com.mahra.inventory.domain.MovementType;
import java.time.Instant;
import java.util.UUID;

public final class InventoryViews {
    private InventoryViews() {}

    /** Seller view. onHand is null for made-to-order items. */
    public record InventoryView(InventoryModel model, Integer onHand, int reserved, int sold, Integer available,
                                Integer leadTimeDays, Availability availability) {}

    /** Public view: no stock figures beyond what a buyer needs. */
    public record AvailabilityView(Availability availability, Integer quantityAvailable, Integer leadTimeDays) {}

    public record MovementView(UUID id, MovementType type, int onHandDelta, int reservedDelta, Integer onHandAfter,
                               int reservedAfter, UUID actorUserId, UUID reservationId, String reason,
                               Instant createdAt) {}
}
