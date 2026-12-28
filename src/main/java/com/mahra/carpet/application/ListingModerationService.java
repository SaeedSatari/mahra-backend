package com.mahra.carpet.application;

import com.mahra.carpet.ListingPublished;
import com.mahra.carpet.application.ListingViews.ListingSummary;
import com.mahra.carpet.application.ListingViews.ListingView;
import com.mahra.carpet.domain.CarpetListing;
import com.mahra.carpet.domain.CarpetListingRepository;
import com.mahra.carpet.domain.ClaimAttribute;
import com.mahra.carpet.domain.ClaimStatus;
import com.mahra.carpet.domain.ListingStatus;
import com.mahra.carpet.domain.VerifierRole;
import com.mahra.shared.audit.AuditLog;
import com.mahra.shared.domain.PageQuery;
import com.mahra.shared.domain.PageResult;
import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import java.time.Clock;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Administrator review queue and claim verification by administrators and experts. */
@Service
@Transactional
public class ListingModerationService {
    private final CarpetListingRepository listings;
    private final ListingAccess access;
    private final ListingAssembler assembler;
    private final AuditLog audit;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    ListingModerationService(CarpetListingRepository listings, ListingAccess access, ListingAssembler assembler,
                             AuditLog audit, ApplicationEventPublisher events, Clock clock) {
        this.listings = listings;
        this.access = access;
        this.assembler = assembler;
        this.audit = audit;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResult<ListingSummary> queue(ListingStatus status, PageQuery page) {
        PageResult<CarpetListing> result = listings.findByStatus(status, page);
        return new PageResult<>(assembler.summaries(result.items()), result.total(), result.page(), result.size());
    }

    public ListingView approve(UUID adminId, UUID listingId) {
        CarpetListing listing = load(listingId);
        listing.approve(clock.instant());
        events.publishEvent(new ListingPublished(listingId));
        audit.record(adminId, "LISTING_APPROVED", "CARPET_LISTING", listingId.toString(), null);
        return assembler.full(listing, true);
    }

    public ListingView reject(UUID adminId, UUID listingId, String reason) {
        CarpetListing listing = load(listingId);
        listing.reject(reason, clock.instant());
        audit.record(adminId, "LISTING_REJECTED", "CARPET_LISTING", listingId.toString(), null);
        return assembler.full(listing, true);
    }

    public ListingView verifyClaim(UUID actorId, Set<String> actorRoles, UUID listingId, ClaimAttribute attribute,
                                   ClaimStatus target, String note) {
        Set<VerifierRole> verifierRoles = EnumSet.noneOf(VerifierRole.class);
        if (ListingAccess.isPrivileged(actorRoles)) {
            verifierRoles.add(VerifierRole.ADMIN);
        }
        if (actorRoles.contains("EXPERT")) {
            verifierRoles.add(VerifierRole.EXPERT);
        }
        if (verifierRoles.isEmpty()) {
            throw new MahraException(ErrorType.FORBIDDEN, "FORBIDDEN_VERIFICATION",
                    "Only administrators and experts can verify claims.");
        }
        CarpetListing listing = load(listingId);
        if (access.isMember(listing.sellerOrganizationId(), actorId)) {
            throw new MahraException(ErrorType.FORBIDDEN, "CONFLICT_OF_INTEREST",
                    "You cannot verify claims on your own organization's listings.");
        }
        listing.verifyClaim(attribute, target, verifierRoles, actorId, note, clock.instant());
        audit.record(actorId, "CLAIM_VERIFICATION_CHANGED", "CARPET_LISTING", listingId.toString(),
                Map.of("attribute", attribute.name(), "status", target.name()));
        if (listing.status() == ListingStatus.APPROVED) {
            events.publishEvent(new com.mahra.carpet.ListingUpdated(listingId));
        }
        return assembler.full(listing, true);
    }

    private CarpetListing load(UUID listingId) {
        return listings.findById(listingId).orElseThrow(ListingAccess::notFound);
    }
}
