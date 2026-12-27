package com.mahra.carpet.domain;

import java.util.Set;

/** Moderation lifecycle. Availability (sold/reserved) is an inventory concern, not part of this status. */
public enum ListingStatus {
    DRAFT, SUBMITTED, APPROVED, REJECTED, ARCHIVED;

    public Set<ListingStatus> allowedNext() {
        return switch (this) {
            case DRAFT -> Set.of(SUBMITTED, ARCHIVED);
            case SUBMITTED -> Set.of(APPROVED, REJECTED, DRAFT);
            case REJECTED -> Set.of(SUBMITTED, DRAFT, ARCHIVED);
            case APPROVED -> Set.of(DRAFT, ARCHIVED);
            case ARCHIVED -> Set.of();
        };
    }

    public boolean canTransitionTo(ListingStatus target) {
        return allowedNext().contains(target);
    }
}
