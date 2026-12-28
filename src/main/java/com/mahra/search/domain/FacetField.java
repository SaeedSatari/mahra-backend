package com.mahra.search.domain;

/** Closed set of facetable columns (the column names never come from user input). */
public enum FacetField {
    REGION("region_code"), DESIGN("design_code"), CARPET_TYPE("carpet_type_code"), CONDITION("condition_code"),
    CURRENCY("currency");

    private final String column;

    FacetField(String column) {
        this.column = column;
    }

    public String column() {
        return column;
    }
}
