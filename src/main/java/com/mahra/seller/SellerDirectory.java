package com.mahra.seller;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** The seller module's public API for other modules. */
public interface SellerDirectory {
    /** Empty when the user has no relationship with the organization. */
    Optional<SellerAccess> accessOf(UUID organizationId, UUID userId);

    Optional<SellerSummary> summary(UUID organizationId);

    /** Batch lookup (two queries) for list views. */
    Map<UUID, SellerSummary> summaries(Collection<UUID> organizationIds);
}
