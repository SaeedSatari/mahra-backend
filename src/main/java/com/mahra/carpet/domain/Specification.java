package com.mahra.carpet.domain;

import java.math.BigDecimal;

/** Technical description of the carpet. Every field is optional while a listing is a draft. */
public record Specification(
        String regionCode, String city, String weavingArea,
        String designCode, String patternNote, String motif,
        String pileMaterial, String warpMaterial, String weftMaterial,
        String knotType, Integer knotDensityRaj, Integer knotsPerDm2,
        BigDecimal widthCm, BigDecimal lengthCm,
        Integer productionYearFrom, Integer productionYearTo,
        Integer naturalDyePercent, Boolean handmade,
        String conditionCode, String damageNotes, String restorationNotes,
        String provenance, String authenticityStatement) {

    public static Specification empty() {
        return new Specification(null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null);
    }
}
