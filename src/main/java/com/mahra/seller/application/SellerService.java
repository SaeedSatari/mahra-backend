package com.mahra.seller.application;

import com.mahra.identity.Role;
import com.mahra.identity.UserDirectory;
import com.mahra.identity.UserSummary;
import com.mahra.seller.application.SellerCommands.RegisterSeller;
import com.mahra.seller.application.SellerCommands.StoreDetails;
import com.mahra.seller.application.SellerCommands.UpdateProfile;
import com.mahra.seller.application.SellerViews.OrganizationView;
import com.mahra.seller.application.SellerViews.PublicStoreView;
import com.mahra.seller.application.SellerViews.StaffView;
import com.mahra.seller.domain.OrganizationStatus;
import com.mahra.seller.domain.SellerOrganization;
import com.mahra.seller.domain.SellerOrganizationRepository;
import com.mahra.seller.domain.StaffMembership;
import com.mahra.seller.domain.StaffMembershipRepository;
import com.mahra.seller.domain.StaffRole;
import com.mahra.seller.domain.Store;
import com.mahra.seller.domain.StoreRepository;
import com.mahra.seller.domain.VerificationLevel;
import com.mahra.shared.audit.AuditLog;
import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seller organizations, stores and staff. Object-level rule: callers who have no relationship with an organization
 * get NOT_FOUND (never FORBIDDEN) so organization ids cannot be probed.
 */
@Service
@Transactional
public class SellerService {
    static final String OWNER = "OWNER";

    private final SellerOrganizationRepository organizations;
    private final StoreRepository stores;
    private final StaffMembershipRepository staff;
    private final UserDirectory users;
    private final AuditLog audit;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    SellerService(SellerOrganizationRepository organizations, StoreRepository stores, StaffMembershipRepository staff,
                  UserDirectory users, AuditLog audit, Clock clock,
                  ApplicationEventPublisher events) {
        this.organizations = organizations;
        this.stores = stores;
        this.staff = staff;
        this.users = users;
        this.audit = audit;
        this.clock = clock;
        this.events = events;
    }

    public OrganizationView register(UUID userId, RegisterSeller cmd) {
        if (organizations.findByOwnerUserId(userId).isPresent()) {
            throw new MahraException(ErrorType.CONFLICT, "ORGANIZATION_EXISTS",
                    "You already own a seller organization.");
        }
        if (stores.existsBySlug(cmd.slug())) {
            throw new MahraException(ErrorType.CONFLICT, "SLUG_TAKEN", "This store address is already taken.");
        }
        var now = clock.instant();
        SellerOrganization org = organizations.save(SellerOrganization.register(userId, cmd.type(),
                cmd.legalName().trim(), cmd.displayName().trim(), cmd.contactEmail(), cmd.contactPhone(), now));
        StoreDetails d = cmd.store();
        Store store = stores.save(Store.create(org.id(), cmd.slug(), d.name().trim(), d.description(),
                d.addressLine(), d.city(), d.province(), d.country().toUpperCase(), d.latitude(), d.longitude(), now));
        users.grantRole(userId, Role.SELLER);
        audit.record(userId, "SELLER_REGISTERED", "SELLER_ORGANIZATION", org.id().toString(), null);
        return OrganizationView.of(org, store, OWNER);
    }

    @Transactional(readOnly = true)
    public List<OrganizationView> mine(UUID userId) {
        Map<UUID, String> access = new java.util.LinkedHashMap<>();
        organizations.findByOwnerUserId(userId).ifPresent(o -> access.put(o.id(), OWNER));
        staff.findByUserId(userId).forEach(m -> access.putIfAbsent(m.organizationId(), m.staffRole().name()));
        if (access.isEmpty()) {
            return List.of();
        }
        Map<UUID, Store> storeByOrg = stores.findByOrganizationIdIn(access.keySet()).stream()
                .collect(Collectors.toMap(Store::organizationId, Function.identity()));
        List<OrganizationView> result = new ArrayList<>();
        for (SellerOrganization o : organizations.findByIdIn(access.keySet())) {
            result.add(OrganizationView.of(o, storeByOrg.get(o.id()), access.get(o.id())));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public OrganizationView get(UUID orgId, UUID userId) {
        SellerOrganization org = load(orgId);
        String access = accessOf(org, userId).orElseThrow(SellerService::notFound);
        return OrganizationView.of(org, stores.findByOrganizationId(orgId).orElse(null), access);
    }

    public OrganizationView updateProfile(UUID orgId, UUID userId, UpdateProfile cmd) {
        SellerOrganization org = load(orgId);
        requireManager(org, userId);
        org.updateProfile(cmd.legalName().trim(), cmd.displayName().trim(), cmd.contactEmail(), cmd.contactPhone(),
                clock.instant());
        audit.record(userId, "SELLER_PROFILE_UPDATED", "SELLER_ORGANIZATION", orgId.toString(), null);
        return OrganizationView.of(org, stores.findByOrganizationId(orgId).orElse(null), accessOf(org, userId).get());
    }

    public OrganizationView updateStore(UUID orgId, UUID userId, StoreDetails d) {
        SellerOrganization org = load(orgId);
        requireManager(org, userId);
        Store store = stores.findByOrganizationId(orgId).orElseThrow(SellerService::notFound);
        store.apply(d.name().trim(), d.description(), d.addressLine(), d.city(), d.province(),
                d.country().toUpperCase(), d.latitude(), d.longitude(), clock.instant());
        audit.record(userId, "STORE_UPDATED", "SELLER_ORGANIZATION", orgId.toString(), null);
        return OrganizationView.of(org, store, accessOf(org, userId).get());
    }

    @Transactional(readOnly = true)
    public List<StaffView> listStaff(UUID orgId, UUID userId) {
        SellerOrganization org = load(orgId);
        requireManager(org, userId);
        List<StaffView> result = new ArrayList<>();
        for (StaffMembership m : staff.findByOrganizationId(orgId)) {
            UserSummary u = users.findById(m.userId()).orElse(null);
            result.add(new StaffView(m.userId(), u == null ? null : u.email(), u == null ? null : u.fullName(),
                    m.staffRole()));
        }
        return result;
    }

    public StaffView addStaff(UUID orgId, UUID actorId, String email, StaffRole role) {
        SellerOrganization org = load(orgId);
        requireManager(org, actorId);
        UserSummary target = users.findByEmail(email).filter(UserSummary::active).orElseThrow(() ->
                new MahraException(ErrorType.NOT_FOUND, "USER_NOT_FOUND", "No active user has this email address."));
        if (target.id().equals(org.ownerUserId())) {
            throw new MahraException(ErrorType.UNPROCESSABLE, "OWNER_IS_NOT_STAFF", "The owner already has full access.");
        }
        if (staff.findByOrganizationIdAndUserId(orgId, target.id()).isPresent()) {
            throw new MahraException(ErrorType.CONFLICT, "ALREADY_STAFF", "This user is already a staff member.");
        }
        staff.save(StaffMembership.add(orgId, target.id(), role, clock.instant()));
        users.grantRole(target.id(), Role.SELLER_STAFF);
        audit.record(actorId, "STAFF_ADDED", "SELLER_ORGANIZATION", orgId.toString(),
                Map.of("userId", target.id().toString(), "role", role.name()));
        return new StaffView(target.id(), target.email(), target.fullName(), role);
    }

    public void removeStaff(UUID orgId, UUID actorId, UUID staffUserId) {
        SellerOrganization org = load(orgId);
        requireManager(org, actorId);
        StaffMembership m = staff.findByOrganizationIdAndUserId(orgId, staffUserId).orElseThrow(() ->
                new MahraException(ErrorType.NOT_FOUND, "STAFF_NOT_FOUND", "Staff member not found."));
        staff.delete(m);
        if (staff.countByUserId(staffUserId) == 0) { // the count query flushes the delete first
            users.revokeRole(staffUserId, Role.SELLER_STAFF);
        }
        audit.record(actorId, "STAFF_REMOVED", "SELLER_ORGANIZATION", orgId.toString(),
                Map.of("userId", staffUserId.toString()));
    }

    /** Admin action. Verification describes the seller only, never the authenticity of listed carpets. */
    public OrganizationView setVerification(UUID actorId, UUID orgId, VerificationLevel level) {
        SellerOrganization org = load(orgId);
        VerificationLevel previous = org.verificationLevel();
        org.verify(level, clock.instant());
        audit.record(actorId, "SELLER_VERIFICATION_CHANGED", "SELLER_ORGANIZATION", orgId.toString(),
                Map.of("from", previous.name(), "to", level.name()));
        events.publishEvent(new com.mahra.seller.SellerVerificationChanged(orgId));
        return OrganizationView.of(org, stores.findByOrganizationId(orgId).orElse(null), "ADMIN");
    }

    @Transactional(readOnly = true)
    public PublicStoreView publicStore(String slug) {
        Store store = stores.findBySlug(slug).orElseThrow(SellerService::notFound);
        SellerOrganization org = organizations.findById(store.organizationId()).orElseThrow(SellerService::notFound);
        if (org.status() != OrganizationStatus.ACTIVE) {
            throw notFound();
        }
        return new PublicStoreView(store.slug(), store.name(), store.description(), store.city(), store.province(),
                store.country(), org.displayName(), org.type(), org.verificationLevel());
    }

    private SellerOrganization load(UUID orgId) {
        return organizations.findById(orgId).orElseThrow(SellerService::notFound);
    }

    private Optional<String> accessOf(SellerOrganization org, UUID userId) {
        if (org.ownerUserId().equals(userId)) {
            return Optional.of(OWNER);
        }
        return staff.findByOrganizationIdAndUserId(org.id(), userId).map(m -> m.staffRole().name());
    }

    private void requireManager(SellerOrganization org, UUID userId) {
        String access = accessOf(org, userId).orElseThrow(SellerService::notFound);
        if (!Set.of(OWNER, StaffRole.MANAGER.name()).contains(access)) {
            throw new MahraException(ErrorType.FORBIDDEN, "FORBIDDEN",
                    "You do not have permission to manage this organization.");
        }
    }

    private static MahraException notFound() {
        return new MahraException(ErrorType.NOT_FOUND, "NOT_FOUND", "Resource not found.");
    }
}
