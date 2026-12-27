package com.mahra.carpet.application;

import com.mahra.carpet.domain.ListingDetails;
import com.mahra.carpet.domain.ReferenceCategory;
import com.mahra.carpet.domain.Specification;
import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import java.util.Collection;
import org.springframework.stereotype.Component;

/** Ensures every coded value exists in the controlled vocabularies. */
@Component
class ReferenceValidator {
    private final ReferenceDataService refs;

    ReferenceValidator(ReferenceDataService refs) {
        this.refs = refs;
    }

    void validate(ListingDetails d) {
        require(ReferenceCategory.CARPET_TYPE, d.carpetTypeCode(), "carpetTypeCode");
        Specification s = d.specification();
        if (s != null) {
            require(ReferenceCategory.REGION, s.regionCode(), "specification.regionCode");
            require(ReferenceCategory.DESIGN, s.designCode(), "specification.designCode");
            require(ReferenceCategory.MATERIAL, s.pileMaterial(), "specification.pileMaterial");
            require(ReferenceCategory.MATERIAL, s.warpMaterial(), "specification.warpMaterial");
            require(ReferenceCategory.MATERIAL, s.weftMaterial(), "specification.weftMaterial");
            require(ReferenceCategory.KNOT_TYPE, s.knotType(), "specification.knotType");
            require(ReferenceCategory.CONDITION, s.conditionCode(), "specification.conditionCode");
        }
        requireAll(ReferenceCategory.COLOR, d.dominantColors(), "dominantColors");
        requireAll(ReferenceCategory.COLOR, d.secondaryColors(), "secondaryColors");
    }

    private void requireAll(ReferenceCategory category, Collection<String> codes, String field) {
        if (codes != null) {
            codes.forEach(c -> require(category, c, field));
        }
    }

    private void require(ReferenceCategory category, String code, String field) {
        if (code == null) {
            return;
        }
        if (refs.list(category).stream().noneMatch(v -> v.code().equals(code))) {
            throw new MahraException(ErrorType.UNPROCESSABLE, "INVALID_REFERENCE",
                    field + " has an unknown value: " + code);
        }
    }
}
