package com.mahra.search.domain;

import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import java.math.BigDecimal;
import java.util.List;

/** All supported filters. Lists mean "any of"; verification lists mean "all of these attributes". */
public record SearchCriteria(String q, List<String> regions, String city, List<String> designs,
                             List<String> carpetTypes, List<String> conditions, List<String> pileMaterials,
                             List<String> colors, String currency, BigDecimal priceMin, BigDecimal priceMax,
                             BigDecimal areaMin, BigDecimal areaMax, BigDecimal widthMin, BigDecimal widthMax,
                             BigDecimal lengthMin, BigDecimal lengthMax, Integer yearFrom, Integer yearTo,
                             List<String> sellerVerifications, List<String> expertVerified,
                             List<String> documentVerified, boolean availableOnly, SearchSort sort) {
    private static final int MAX_LIST = 20;

    public SearchCriteria {
        regions = clean(regions);
        designs = clean(designs);
        carpetTypes = clean(carpetTypes);
        conditions = clean(conditions);
        pileMaterials = clean(pileMaterials);
        colors = clean(colors);
        sellerVerifications = clean(sellerVerifications);
        expertVerified = clean(expertVerified);
        documentVerified = clean(documentVerified);
        q = q == null || q.isBlank() ? null : q.trim();
        city = city == null || city.isBlank() ? null : city.trim();
        currency = currency == null || currency.isBlank() ? null : currency.trim().toUpperCase();
        sort = sort == null ? SearchSort.NEWEST : sort;
        if (q != null && q.length() > 100) {
            throw invalid("The search text is limited to 100 characters.");
        }
        boolean priceFilter = priceMin != null || priceMax != null;
        if ((priceFilter || sort == SearchSort.PRICE_ASC || sort == SearchSort.PRICE_DESC) && currency == null) {
            throw invalid("Filtering or sorting by price requires the currency parameter (prices in different "
                    + "currencies are never compared).");
        }
        if (priceMin != null && priceMax != null && priceMin.compareTo(priceMax) > 0) {
            throw invalid("priceMin must not exceed priceMax.");
        }
        if (yearFrom != null && yearTo != null && yearFrom > yearTo) {
            throw invalid("yearFrom must not exceed yearTo.");
        }
    }

    private static List<String> clean(List<String> in) {
        if (in == null) {
            return List.of();
        }
        List<String> out = in.stream().filter(v -> v != null && !v.isBlank()).map(String::trim).distinct().toList();
        if (out.size() > MAX_LIST) {
            throw invalid("A filter accepts at most " + MAX_LIST + " values.");
        }
        return out;
    }

    private static MahraException invalid(String message) {
        return new MahraException(ErrorType.VALIDATION, "INVALID_SEARCH", message);
    }
}
