package com.mahra.carpet;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The carpet module's public API for other modules. */
public interface ListingDirectory {
    Optional<ListingInfo> info(UUID listingId);

    Optional<ListingSnapshot> snapshot(UUID listingId);

    List<UUID> approvedListingIdsOf(UUID organizationId);

    /** Pages through all approved listings (used to rebuild the search index). */
    List<UUID> approvedListingIds(int page, int size);
}
