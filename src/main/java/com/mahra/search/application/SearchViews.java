package com.mahra.search.application;

import com.mahra.search.domain.FacetField;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class SearchViews {
    private SearchViews() {}

    public record SearchHit(UUID listingId, String title, BigDecimal priceAmount, String currency,
                            String carpetTypeCode, String regionCode, String city, String designCode,
                            String conditionCode, BigDecimal widthCm, BigDecimal lengthCm, BigDecimal areaM2,
                            String availability, String thumbUrl, UUID sellerOrganizationId, String sellerName,
                            String sellerVerification, Instant publishedAt) {}

    public record SearchResult(List<SearchHit> items, long total, int page, int size,
                               Map<FacetField, Map<String, Long>> facets) {}
}
