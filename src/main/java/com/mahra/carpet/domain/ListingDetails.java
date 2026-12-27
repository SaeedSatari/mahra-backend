package com.mahra.carpet.domain;

import java.math.BigDecimal;
import java.util.Set;

public record ListingDetails(String title, String description, String carpetTypeCode, SaleType saleType,
                             Specification specification, Set<String> dominantColors, Set<String> secondaryColors,
                             BigDecimal priceAmount, String currency) {}
