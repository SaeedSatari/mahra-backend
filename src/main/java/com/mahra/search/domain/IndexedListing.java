package com.mahra.search.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Everything stored in the search read model for one listing. searchText is already normalized. */
public record IndexedListing(UUID listingId, UUID organizationId, String title, String carpetTypeCode,
                             String regionCode, String city, String designCode, String pileMaterial,
                             String conditionCode, BigDecimal widthCm, BigDecimal lengthCm, BigDecimal areaM2,
                             Integer yearFrom, Integer yearTo, BigDecimal priceAmount, String currency,
                             String sellerVerification, String availability, UUID primaryMediaId,
                             Instant publishedAt, String searchText, Set<String> dominantColors,
                             Set<String> secondaryColors, Map<String, String> verifiedClaims) {}
