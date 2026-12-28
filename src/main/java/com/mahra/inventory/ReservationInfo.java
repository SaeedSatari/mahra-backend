package com.mahra.inventory;

import java.time.Instant;
import java.util.UUID;

public record ReservationInfo(UUID id, UUID listingId, UUID buyerUserId, int quantity, Instant expiresAt,
                              String status) {}
