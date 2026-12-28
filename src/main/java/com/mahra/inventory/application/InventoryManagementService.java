package com.mahra.inventory.application;

import com.mahra.carpet.ListingDirectory;
import com.mahra.carpet.ListingInfo;
import com.mahra.inventory.Availability;
import com.mahra.inventory.AvailabilityChanged;
import com.mahra.inventory.application.InventoryViews.AvailabilityView;
import com.mahra.inventory.application.InventoryViews.InventoryView;
import com.mahra.inventory.application.InventoryViews.MovementView;
import com.mahra.inventory.domain.InventoryItem;
import com.mahra.inventory.domain.InventoryItemRepository;
import com.mahra.inventory.domain.InventoryModel;
import com.mahra.inventory.domain.InventoryMovement;
import com.mahra.inventory.domain.MovementRepository;
import com.mahra.inventory.domain.MovementType;
import com.mahra.seller.SellerAccess;
import com.mahra.seller.SellerDirectory;
import com.mahra.shared.audit.AuditLog;
import com.mahra.shared.domain.PageQuery;
import com.mahra.shared.domain.PageResult;
import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Seller-facing inventory management and the public availability view. */
@Service
@Transactional
public class InventoryManagementService {
    private final InventoryItemRepository items;
    private final MovementRepository movements;
    private final ListingDirectory listings;
    private final SellerDirectory sellers;
    private final InventoryService inventory;
    private final AuditLog audit;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    InventoryManagementService(InventoryItemRepository items, MovementRepository movements, ListingDirectory listings,
                               SellerDirectory sellers, InventoryService inventory, AuditLog audit,
                               ApplicationEventPublisher events, Clock clock) {
        this.items = items;
        this.movements = movements;
        this.listings = listings;
        this.sellers = sellers;
        this.inventory = inventory;
        this.audit = audit;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public InventoryView view(UUID userId, UUID listingId) {
        requireMember(userId, listingId);
        return items.findByListingId(listingId).map(InventoryManagementService::toView).orElseThrow(
                () -> new MahraException(ErrorType.NOT_FOUND, "INVENTORY_NOT_CONFIGURED",
                        "No inventory has been set up for this listing yet."));
    }

    public InventoryView configure(UUID userId, UUID listingId, InventoryModel model, Integer quantity,
                                   Integer leadTimeDays, String reason) {
        ListingInfo info = requireMember(userId, listingId);
        SellerAccess access = sellers.accessOf(info.organizationId(), userId).orElseThrow(
                InventoryManagementService::notFound);
        if (!access.canManageCatalog()) {
            throw new MahraException(ErrorType.FORBIDDEN, "FORBIDDEN", "Your role cannot manage inventory.");
        }
        Instant now = clock.instant();
        var existing = items.lockByListingId(listingId);
        InventoryItem item;
        Availability before;
        int onHandBefore;
        if (existing.isPresent()) {
            item = existing.get();
            before = item.availability();
            onHandBefore = item.onHand() == null ? 0 : item.onHand();
            item.configure(model, quantity, leadTimeDays, now);
        } else {
            item = InventoryItem.create(listingId, model, quantity, leadTimeDays, now);
            before = null;
            onHandBefore = 0;
        }
        items.save(item);
        int onHandAfter = item.onHand() == null ? 0 : item.onHand();
        movements.save(InventoryMovement.of(item, existing.isPresent() ? MovementType.ADJUST : MovementType.INITIAL,
                onHandAfter - onHandBefore, 0, userId, null, reason, now));
        audit.record(userId, "INVENTORY_CONFIGURED", "CARPET_LISTING", listingId.toString(),
                Map.of("model", model.name()));
        if (before == null || before != item.availability()) {
            events.publishEvent(new AvailabilityChanged(listingId, item.availability()));
        }
        return toView(item);
    }

    @Transactional(readOnly = true)
    public PageResult<MovementView> movements(UUID userId, UUID listingId, PageQuery page) {
        requireMember(userId, listingId);
        return movements.findByListing(listingId, page).map(m -> new MovementView(m.id(), m.type(), m.onHandDelta(),
                m.reservedDelta(), m.onHandAfter(), m.reservedAfter(), m.actorUserId(), m.reservationId(),
                m.reason(), m.createdAt()));
    }

    @Transactional(readOnly = true)
    public AvailabilityView publicAvailability(UUID listingId) {
        ListingInfo info = listings.info(listingId).filter(i -> "APPROVED".equals(i.status()))
                .orElseThrow(InventoryManagementService::notFound);
        return items.findByListingId(info.id()).map(i -> new AvailabilityView(i.availability(),
                i.model() == InventoryModel.MADE_TO_ORDER ? null : Math.max(0, i.available()), i.leadTimeDays()))
                .orElse(new AvailabilityView(Availability.AVAILABLE, 1, null));
    }

    private ListingInfo requireMember(UUID userId, UUID listingId) {
        ListingInfo info = listings.info(listingId).orElseThrow(InventoryManagementService::notFound);
        sellers.accessOf(info.organizationId(), userId).orElseThrow(InventoryManagementService::notFound);
        return info;
    }

    private static InventoryView toView(InventoryItem i) {
        return new InventoryView(i.model(), i.onHand(), i.reserved(), i.sold(),
                i.model() == InventoryModel.MADE_TO_ORDER ? null : i.available(), i.leadTimeDays(), i.availability());
    }

    private static MahraException notFound() {
        return new MahraException(ErrorType.NOT_FOUND, "NOT_FOUND", "Resource not found.");
    }
}
