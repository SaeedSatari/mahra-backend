package com.mahra.carpet.domain;

import java.util.Optional;

/** Supported currencies are rows in the `currencies` table, not code. */
public interface CurrencyCatalog {
    record CurrencyInfo(String code, int minorUnits) {}

    Optional<CurrencyInfo> findActive(String code);
}
