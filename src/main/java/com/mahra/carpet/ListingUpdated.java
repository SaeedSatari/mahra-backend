package com.mahra.carpet;

import java.util.UUID;

/** A live (approved) listing changed in a way that matters to search: price or claim verification. */
public record ListingUpdated(UUID listingId) {}
