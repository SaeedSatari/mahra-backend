package com.mahra.carpet;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Read-only description of a listing for other modules (search). verifiedClaims holds only claims that are
 * DOCUMENT_VERIFIED or EXPERT_VERIFIED. searchText contains the free text plus Persian and English names of the
 * coded values, so a listing can be found by "اصفهان" as well as "Isfahan".
 */
public record ListingSnapshot(UUID id, UUID organizationId, String status, String title, String carpetTypeCode,
                              String regionCode, String city, String designCode, String pileMaterial,
                              String conditionCode, BigDecimal widthCm, BigDecimal lengthCm, BigDecimal areaM2,
                              Integer productionYearFrom, Integer productionYearTo, BigDecimal priceAmount,
                              String currency, Set<String> dominantColors, Set<String> secondaryColors,
                              Map<String, String> verifiedClaims, UUID primaryMediaId, Instant publishedAt,
                              String searchText) {}
