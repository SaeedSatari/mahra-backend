package com.mahra.search.application;

import com.mahra.media.MediaApi;
import com.mahra.media.MediaUrls;
import com.mahra.search.application.SearchViews.SearchHit;
import com.mahra.search.application.SearchViews.SearchResult;
import com.mahra.search.domain.FacetField;
import com.mahra.search.domain.SearchCriteria;
import com.mahra.search.domain.SearchRepository;
import com.mahra.search.domain.SearchRow;
import com.mahra.seller.SellerDirectory;
import com.mahra.seller.SellerSummary;
import com.mahra.shared.domain.PageQuery;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SearchService {
    private static final int FEATURED_LIMIT = 12;
    private static final int RELATED_LIMIT = 8;

    private final SearchRepository repository;
    private final MediaApi media;
    private final SellerDirectory sellers;

    SearchService(SearchRepository repository, MediaApi media, SellerDirectory sellers) {
        this.repository = repository;
        this.media = media;
        this.sellers = sellers;
    }

    public SearchResult search(SearchCriteria criteria, PageQuery page, boolean withFacets) {
        long total = repository.count(criteria);
        List<SearchRow> rows = total == 0 ? List.of()
                : repository.search(criteria, page.size(), page.page() * page.size());
        Map<FacetField, Map<String, Long>> facets = new EnumMap<>(FacetField.class);
        if (withFacets) {
            for (FacetField f : FacetField.values()) {
                facets.put(f, repository.facet(criteria, f));
            }
        }
        return new SearchResult(hits(rows), total, page.page(), page.size(), facets);
    }

    public List<SearchHit> related(UUID listingId) {
        return hits(repository.related(listingId, RELATED_LIMIT));
    }

    public List<SearchHit> featured() {
        return hits(repository.featured(FEATURED_LIMIT));
    }

    /** Hits for the given ids in that order; ids that are not (or no longer) searchable are skipped. */
    public List<SearchHit> byIdsInOrder(List<UUID> ids) {
        Map<UUID, SearchRow> byId = new java.util.HashMap<>();
        repository.findByIds(ids).forEach(r -> byId.put(r.listingId(), r));
        List<SearchRow> ordered = new ArrayList<>();
        for (UUID id : ids) {
            SearchRow r = byId.get(id);
            if (r != null) {
                ordered.add(r);
            }
        }
        return hits(ordered);
    }

    /** Two batched lookups (thumbnails, sellers) regardless of how many rows there are. */
    private List<SearchHit> hits(List<SearchRow> rows) {
        Set<UUID> mediaIds = new HashSet<>();
        Set<UUID> orgIds = new HashSet<>();
        for (SearchRow r : rows) {
            if (r.primaryMediaId() != null) {
                mediaIds.add(r.primaryMediaId());
            }
            orgIds.add(r.organizationId());
        }
        Map<UUID, MediaUrls> urls = media.urls(mediaIds);
        Map<UUID, SellerSummary> orgs = sellers.summaries(orgIds);
        List<SearchHit> result = new ArrayList<>();
        for (SearchRow r : rows) {
            MediaUrls u = r.primaryMediaId() == null ? null : urls.get(r.primaryMediaId());
            SellerSummary s = orgs.get(r.organizationId());
            result.add(new SearchHit(r.listingId(), r.title(), r.priceAmount(), r.currency(), r.carpetTypeCode(),
                    r.regionCode(), r.city(), r.designCode(), r.conditionCode(), r.widthCm(), r.lengthCm(),
                    r.areaM2(), r.availability(), u == null ? null : u.thumb(), r.organizationId(),
                    s == null ? null : s.displayName(), r.sellerVerification(), r.publishedAt()));
        }
        return result;
    }
}
