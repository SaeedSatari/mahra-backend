package com.mahra.carpet;

import java.util.UUID;

/** Published when a listing stops being publicly visible (unpublished, archived). */
public record ListingUnpublished(UUID listingId) {}
