package com.mahra.carpet.api;

import com.mahra.carpet.domain.ListingDetails;
import com.mahra.carpet.domain.SaleType;
import com.mahra.carpet.domain.Specification;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.Set;

/** Request DTOs with validation. Only listed fields can be set (no mass assignment). */
final class ListingRequests {
    private ListingRequests() {}

    record SpecificationRequest(
            @Size(max = 40) String regionCode, @Size(max = 100) String city, @Size(max = 150) String weavingArea,
            @Size(max = 40) String designCode, @Size(max = 200) String patternNote, @Size(max = 200) String motif,
            @Size(max = 40) String pileMaterial, @Size(max = 40) String warpMaterial, @Size(max = 40) String weftMaterial,
            @Size(max = 40) String knotType, @Min(1) @Max(200) Integer knotDensityRaj,
            @Min(1) @Max(5000) Integer knotsPerDm2,
            @DecimalMin("1.0") @DecimalMax("3000.0") @Digits(integer = 4, fraction = 1) BigDecimal widthCm,
            @DecimalMin("1.0") @DecimalMax("3000.0") @Digits(integer = 4, fraction = 1) BigDecimal lengthCm,
            @Min(1) @Max(2200) Integer productionYearFrom, @Min(1) @Max(2200) Integer productionYearTo,
            @Min(0) @Max(100) Integer naturalDyePercent, Boolean handmade,
            @Size(max = 40) String conditionCode, @Size(max = 4000) String damageNotes,
            @Size(max = 4000) String restorationNotes, @Size(max = 4000) String provenance,
            @Size(max = 4000) String authenticityStatement) {

        Specification toDomain() {
            return new Specification(regionCode, city, weavingArea, designCode, patternNote, motif, pileMaterial,
                    warpMaterial, weftMaterial, knotType, knotDensityRaj, knotsPerDm2, widthCm, lengthCm,
                    productionYearFrom, productionYearTo, naturalDyePercent, handmade, conditionCode, damageNotes,
                    restorationNotes, provenance, authenticityStatement);
        }
    }

    record ListingRequest(
            @NotBlank @Size(max = 200) String title, @Size(max = 8000) String description,
            @NotBlank @Size(max = 40) String carpetTypeCode, SaleType saleType,
            @Valid SpecificationRequest specification,
            @Size(max = 6) Set<String> dominantColors, @Size(max = 10) Set<String> secondaryColors,
            @DecimalMin(value = "0.0", inclusive = false) @Digits(integer = 15, fraction = 4) BigDecimal priceAmount,
            @Pattern(regexp = "^[A-Z]{3}$", message = "must be a 3-letter ISO 4217 code") String currency) {

        ListingDetails toDomain() {
            return new ListingDetails(title, description, carpetTypeCode, saleType,
                    specification == null ? Specification.empty() : specification.toDomain(),
                    dominantColors, secondaryColors, priceAmount, currency);
        }
    }
}
