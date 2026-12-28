package com.mahra.search.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SearchRow(UUID listingId, UUID organizationId, String title, String carpetTypeCode, String regionCode,
                        String city, String designCode, String conditionCode, BigDecimal widthCm,
                        BigDecimal lengthCm, BigDecimal areaM2, BigDecimal priceAmount, String currency,
                        String sellerVerification, String availability, UUID primaryMediaId, Instant publishedAt) {}
