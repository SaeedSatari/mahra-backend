package com.mahra.carpet.domain;

public enum MediaRole {
    IMAGE, BACKSIDE, DETAIL, CONDITION, RESTORATION, DOCUMENT, EXPERT_REPORT;

    public boolean isDocument() {
        return this == DOCUMENT || this == EXPERT_REPORT;
    }
}
