package com.mahra.seller;

import java.util.UUID;

/** Public-safe description of a seller organization. */
public record SellerSummary(UUID id, String displayName, String type, String verificationLevel, String storeSlug,
                            boolean active) {}
