package com.mahra.carpet.application;

import com.mahra.carpet.domain.ClaimAttribute;
import com.mahra.carpet.domain.ClaimStatus;
import com.mahra.carpet.domain.ListingStatus;
import com.mahra.carpet.domain.MediaRole;
import com.mahra.carpet.domain.SaleType;
import com.mahra.carpet.domain.Specification;
import com.mahra.media.MediaUrls;
import com.mahra.seller.SellerSummary;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Read models. Entities never leave the application layer. */
public final class ListingViews {
    private ListingViews() {}

    public record ClaimView(ClaimAttribute attribute, ClaimStatus status, Instant verifiedAt, UUID evidenceMediaId,
                            String note) {}

    /** For public viewers urls.download is always null and documents are not listed at all. */
    public record MediaItemView(UUID mediaId, MediaRole role, int position, boolean primary, MediaUrls urls) {}

    public record ListingView(UUID id, SellerSummary seller, String title, String description, String carpetTypeCode,
                              SaleType saleType, ListingStatus status, String rejectionReason, BigDecimal priceAmount,
                              String currency, Specification specification, List<String> dominantColors,
                              List<String> secondaryColors, List<ClaimView> claims, List<MediaItemView> media,
                              Instant publishedAt, Instant createdAt, Instant updatedAt) {}

    public record ListingSummary(UUID id, String title, ListingStatus status, BigDecimal priceAmount, String currency,
                                 String carpetTypeCode, String regionCode, BigDecimal widthCm, BigDecimal lengthCm,
                                 String thumbUrl, UUID sellerOrganizationId, String sellerName,
                                 String sellerVerificationLevel) {}
}
