package com.mahra.carpet;

import java.util.UUID;

/** Published when a listing becomes publicly visible. Consumed by search (Phase 3 part B) and analytics. */
public record ListingPublished(UUID listingId) {}
