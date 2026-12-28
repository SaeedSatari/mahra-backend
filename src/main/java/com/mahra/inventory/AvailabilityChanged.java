package com.mahra.inventory;

import java.util.UUID;

public record AvailabilityChanged(UUID listingId, Availability availability) {}
