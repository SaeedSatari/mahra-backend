package com.mahra.search.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface SearchRepository {
    void upsert(IndexedListing listing);

    void remove(UUID listingId);

    void updateAvailability(UUID listingId, String availability);

    boolean isIndexed(UUID listingId);

    List<SearchRow> search(SearchCriteria criteria, int limit, int offset);

    long count(SearchCriteria criteria);

    Map<String, Long> facet(SearchCriteria criteria, FacetField field);

    List<SearchRow> findByIds(Collection<UUID> ids);

    List<SearchRow> related(UUID listingId, int limit);

    void feature(UUID listingId, int position, Instant until, UUID actorUserId, Instant now);

    boolean unfeature(UUID listingId);

    List<SearchRow> featured(int limit);
}
