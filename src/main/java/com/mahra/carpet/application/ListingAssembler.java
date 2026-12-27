package com.mahra.carpet.application;

import com.mahra.carpet.application.ListingViews.ClaimView;
import com.mahra.carpet.application.ListingViews.ListingSummary;
import com.mahra.carpet.application.ListingViews.ListingView;
import com.mahra.carpet.application.ListingViews.MediaItemView;
import com.mahra.carpet.domain.CarpetListing;
import com.mahra.carpet.domain.ClaimAttribute;
import com.mahra.carpet.domain.ClaimStatus;
import com.mahra.carpet.domain.ListingClaim;
import com.mahra.carpet.domain.ListingMedia;
import com.mahra.media.MediaApi;
import com.mahra.media.MediaUrls;
import com.mahra.seller.SellerDirectory;
import com.mahra.seller.SellerSummary;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Builds read models. Must run inside the caller's transaction (lazy collections). */
@Component
class ListingAssembler {
    private final MediaApi media;
    private final SellerDirectory sellers;

    ListingAssembler(MediaApi media, SellerDirectory sellers) {
        this.media = media;
        this.sellers = sellers;
    }

    ListingView full(CarpetListing l, boolean privateView) {
        Map<UUID, MediaUrls> urls = media.urls(l.media().stream().map(ListingMedia::mediaId).toList());
        List<MediaItemView> items = new ArrayList<>();
        for (ListingMedia m : l.media()) {
            if (m.role().isDocument() && !privateView) {
                continue; // supporting documents are private
            }
            MediaUrls u = urls.get(m.mediaId());
            if (u != null && !privateView) {
                u = new MediaUrls(u.thumb(), u.large(), null); // originals may carry EXIF data
            }
            items.add(new MediaItemView(m.mediaId(), m.role(), m.position(), m.isPrimaryImage(), u));
        }
        List<ClaimView> claims = new ArrayList<>();
        for (ClaimAttribute attribute : ClaimAttribute.values()) {
            ListingClaim c = l.claims().get(attribute);
            claims.add(c == null
                    ? new ClaimView(attribute, ClaimStatus.UNVERIFIED, null, null, null)
                    : new ClaimView(attribute, c.status(), c.verifiedAt(),
                            privateView ? c.evidenceMediaId() : null, privateView ? c.note() : null));
        }
        SellerSummary seller = sellers.summary(l.sellerOrganizationId()).orElse(null);
        return new ListingView(l.id(), seller, l.title(), l.description(), l.carpetTypeCode(), l.saleType(),
                l.status(), privateView ? l.rejectionReason() : null, l.priceAmount(), l.currency(),
                l.specification(), List.copyOf(l.dominantColors()), List.copyOf(l.secondaryColors()), claims, items,
                l.publishedAt(), l.createdAt(), l.updatedAt());
    }

    /** Two batched lookups (media urls, sellers) regardless of page size. */
    List<ListingSummary> summaries(List<CarpetListing> listings) {
        Set<UUID> mediaIds = new HashSet<>();
        Set<UUID> orgIds = new HashSet<>();
        for (CarpetListing l : listings) {
            ListingMedia primary = l.primaryImage();
            if (primary != null) {
                mediaIds.add(primary.mediaId());
            }
            orgIds.add(l.sellerOrganizationId());
        }
        Map<UUID, MediaUrls> urls = media.urls(mediaIds);
        Map<UUID, SellerSummary> orgs = sellers.summaries(orgIds);
        List<ListingSummary> result = new ArrayList<>();
        for (CarpetListing l : listings) {
            ListingMedia primary = l.primaryImage();
            MediaUrls u = primary == null ? null : urls.get(primary.mediaId());
            SellerSummary s = orgs.get(l.sellerOrganizationId());
            result.add(new ListingSummary(l.id(), l.title(), l.status(), l.priceAmount(), l.currency(),
                    l.carpetTypeCode(), l.regionCode(), l.widthCm(), l.lengthCm(), u == null ? null : u.thumb(),
                    l.sellerOrganizationId(), s == null ? null : s.displayName(),
                    s == null ? null : s.verificationLevel()));
        }
        return result;
    }
}
