package com.mahra.carpet.application;

import com.mahra.carpet.ListingPublished;
import com.mahra.carpet.ListingUnpublished;
import com.mahra.carpet.application.ListingViews.ListingSummary;
import com.mahra.carpet.application.ListingViews.ListingView;
import com.mahra.carpet.domain.CarpetListing;
import com.mahra.carpet.domain.CarpetListingRepository;
import com.mahra.carpet.domain.CurrencyCatalog;
import com.mahra.carpet.domain.ListingDetails;
import com.mahra.carpet.domain.ListingStatus;
import com.mahra.shared.audit.AuditLog;
import com.mahra.shared.domain.PageQuery;
import com.mahra.shared.domain.PageResult;
import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Listing CRUD and seller-driven lifecycle. Moderation lives in ListingModerationService. */
@Service
@Transactional
public class ListingService {
    private final CarpetListingRepository listings;
    private final ReferenceValidator references;
    private final CurrencyCatalog currencies;
    private final ListingAccess access;
    private final ListingAssembler assembler;
    private final AuditLog audit;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    ListingService(CarpetListingRepository listings, ReferenceValidator references, CurrencyCatalog currencies,
                   ListingAccess access, ListingAssembler assembler, AuditLog audit,
                   ApplicationEventPublisher events, Clock clock) {
        this.listings = listings;
        this.references = references;
        this.currencies = currencies;
        this.access = access;
        this.assembler = assembler;
        this.audit = audit;
        this.events = events;
        this.clock = clock;
    }

    public ListingView create(UUID userId, UUID organizationId, ListingDetails details) {
        access.requireCatalogAccess(organizationId, userId);
        references.validate(details);
        CarpetListing listing = CarpetListing.createDraft(organizationId, userId, details,
                minorUnits(details.currency()), clock.instant());
        listings.save(listing);
        audit.record(userId, "LISTING_CREATED", "CARPET_LISTING", listing.id().toString(), null);
        return assembler.full(listing, true);
    }

    public ListingView update(UUID userId, UUID listingId, ListingDetails details) {
        CarpetListing listing = loadForManage(userId, listingId);
        references.validate(details);
        listing.updateDetails(details, minorUnits(details.currency()), clock.instant());
        audit.record(userId, "LISTING_UPDATED", "CARPET_LISTING", listingId.toString(), null);
        return assembler.full(listing, true);
    }

    public ListingView changePrice(UUID userId, UUID listingId, BigDecimal amount, String currency) {
        CarpetListing listing = loadForManage(userId, listingId);
        listing.changePrice(amount, currency, minorUnits(currency), clock.instant());
        audit.record(userId, "LISTING_PRICE_CHANGED", "CARPET_LISTING", listingId.toString(),
                Map.of("currency", currency));
        if (listing.status() == ListingStatus.APPROVED) {
            events.publishEvent(new com.mahra.carpet.ListingUpdated(listingId));
        }
        return assembler.full(listing, true);
    }

    @Transactional(readOnly = true)
    public ListingView get(UUID listingId, Optional<UUID> viewerId, Set<String> viewerRoles) {
        CarpetListing listing = listings.findById(listingId).orElseThrow(ListingAccess::notFound);
        boolean privateView = ListingAccess.isPrivileged(viewerRoles)
                || viewerId.map(u -> access.isMember(listing.sellerOrganizationId(), u)).orElse(false);
        if (listing.status() != ListingStatus.APPROVED && !privateView) {
            throw ListingAccess.notFound();
        }
        return assembler.full(listing, privateView);
    }

    @Transactional(readOnly = true)
    public PageResult<ListingSummary> listForOrganization(UUID userId, UUID organizationId, ListingStatus status,
                                                          PageQuery page) {
        access.requireMember(organizationId, userId);
        PageResult<CarpetListing> result = listings.findByOrganization(organizationId, status, page);
        return summarize(result);
    }

    @Transactional(readOnly = true)
    public PageResult<ListingSummary> listApproved(PageQuery page) {
        return summarize(listings.findByStatus(ListingStatus.APPROVED, page));
    }

    public ListingView submit(UUID userId, UUID listingId) {
        return transition(userId, listingId, "LISTING_SUBMITTED", l -> l.submit(clock.instant()));
    }

    public ListingView withdraw(UUID userId, UUID listingId) {
        return transition(userId, listingId, "LISTING_WITHDRAWN", l -> l.withdraw(clock.instant()));
    }

    public ListingView unpublish(UUID userId, UUID listingId) {
        return transition(userId, listingId, "LISTING_UNPUBLISHED", l -> {
            l.unpublish(clock.instant());
            events.publishEvent(new ListingUnpublished(l.id()));
        });
    }

    public ListingView archive(UUID userId, UUID listingId) {
        return transition(userId, listingId, "LISTING_ARCHIVED", l -> {
            boolean wasLive = l.status() == ListingStatus.APPROVED;
            l.archive(clock.instant());
            if (wasLive) {
                events.publishEvent(new ListingUnpublished(l.id()));
            }
        });
    }

    private ListingView transition(UUID userId, UUID listingId, String auditAction, Consumer<CarpetListing> action) {
        CarpetListing listing = loadForManage(userId, listingId);
        action.accept(listing);
        audit.record(userId, auditAction, "CARPET_LISTING", listingId.toString(), null);
        return assembler.full(listing, true);
    }

    private CarpetListing loadForManage(UUID userId, UUID listingId) {
        CarpetListing listing = listings.findById(listingId).orElseThrow(ListingAccess::notFound);
        access.requireCatalogAccess(listing.sellerOrganizationId(), userId);
        return listing;
    }

    private PageResult<ListingSummary> summarize(PageResult<CarpetListing> page) {
        var summaries = assembler.summaries(page.items());
        return new PageResult<>(summaries, page.total(), page.page(), page.size());
    }

    private int minorUnits(String currency) {
        if (currency == null) {
            return 0;
        }
        return currencies.findActive(currency).orElseThrow(() -> new MahraException(ErrorType.UNPROCESSABLE,
                "UNSUPPORTED_CURRENCY", "Currency " + currency + " is not supported.")).minorUnits();
    }
}
