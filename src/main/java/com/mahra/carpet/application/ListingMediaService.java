package com.mahra.carpet.application;

import com.mahra.carpet.application.ListingViews.ListingView;
import com.mahra.carpet.domain.CarpetListing;
import com.mahra.carpet.domain.CarpetListingRepository;
import com.mahra.carpet.domain.ClaimAttribute;
import com.mahra.carpet.domain.MediaRole;
import com.mahra.media.MediaApi;
import com.mahra.media.MediaPurpose;
import com.mahra.shared.audit.AuditLog;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Images, documents and claim evidence of a listing. */
@Service
@Transactional
public class ListingMediaService {
    private final CarpetListingRepository listings;
    private final ListingAccess access;
    private final ListingAssembler assembler;
    private final MediaApi mediaApi;
    private final AuditLog audit;
    private final Clock clock;

    ListingMediaService(CarpetListingRepository listings, ListingAccess access, ListingAssembler assembler,
                        MediaApi mediaApi, AuditLog audit, Clock clock) {
        this.listings = listings;
        this.access = access;
        this.assembler = assembler;
        this.mediaApi = mediaApi;
        this.audit = audit;
        this.clock = clock;
    }

    public ListingView attach(UUID userId, UUID listingId, UUID mediaId, MediaRole role) {
        CarpetListing listing = load(userId, listingId);
        mediaApi.requireAttachable(mediaId, userId,
                role.isDocument() ? MediaPurpose.LISTING_DOCUMENT : MediaPurpose.LISTING_IMAGE);
        listing.attachMedia(mediaId, role, clock.instant());
        mediaApi.markAttached(mediaId);
        audit.record(userId, "LISTING_MEDIA_ATTACHED", "CARPET_LISTING", listingId.toString(),
                Map.of("mediaId", mediaId.toString(), "role", role.name()));
        return assembler.full(listing, true);
    }

    public ListingView detach(UUID userId, UUID listingId, UUID mediaId) {
        CarpetListing listing = load(userId, listingId);
        listing.detachMedia(mediaId, clock.instant());
        mediaApi.markDetached(mediaId);
        audit.record(userId, "LISTING_MEDIA_DETACHED", "CARPET_LISTING", listingId.toString(),
                Map.of("mediaId", mediaId.toString()));
        return assembler.full(listing, true);
    }

    public ListingView setPrimary(UUID userId, UUID listingId, UUID mediaId) {
        CarpetListing listing = load(userId, listingId);
        listing.setPrimary(mediaId, clock.instant());
        return assembler.full(listing, true);
    }

    public ListingView reorder(UUID userId, UUID listingId, List<UUID> orderedMediaIds) {
        CarpetListing listing = load(userId, listingId);
        listing.reorderMedia(orderedMediaIds, clock.instant());
        return assembler.full(listing, true);
    }

    public ListingView attachEvidence(UUID userId, UUID listingId, ClaimAttribute attribute, UUID mediaId) {
        CarpetListing listing = load(userId, listingId);
        listing.attachEvidence(attribute, mediaId, clock.instant());
        audit.record(userId, "CLAIM_EVIDENCE_ATTACHED", "CARPET_LISTING", listingId.toString(),
                Map.of("attribute", attribute.name()));
        return assembler.full(listing, true);
    }

    private CarpetListing load(UUID userId, UUID listingId) {
        CarpetListing listing = listings.findById(listingId).orElseThrow(ListingAccess::notFound);
        access.requireCatalogAccess(listing.sellerOrganizationId(), userId);
        return listing;
    }
}
