package com.mahra.carpet.domain;

import java.util.Arrays;
import java.util.Optional;

public enum ReferenceCategory {
    REGION("regions"), DESIGN("designs"), MATERIAL("materials"), COLOR("colors"), CARPET_TYPE("carpet-types"),
    CONDITION("conditions"), KNOT_TYPE("knot-types");

    private final String slug;

    ReferenceCategory(String slug) {
        this.slug = slug;
    }

    public String slug() {
        return slug;
    }

    public static Optional<ReferenceCategory> fromSlug(String slug) {
        return Arrays.stream(values()).filter(c -> c.slug.equals(slug)).findFirst();
    }
}
