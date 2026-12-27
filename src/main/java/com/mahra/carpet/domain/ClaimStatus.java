package com.mahra.carpet.domain;

/** Ordered by strength. A seller can only ever produce SELLER_DECLARED. */
public enum ClaimStatus {
    UNVERIFIED, SELLER_DECLARED, DOCUMENT_VERIFIED, EXPERT_VERIFIED
}
