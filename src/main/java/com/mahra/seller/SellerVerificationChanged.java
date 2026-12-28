package com.mahra.seller;

import java.util.UUID;

/** Published when an organization's verification level changes (affects search filters). */
public record SellerVerificationChanged(UUID organizationId) {}
