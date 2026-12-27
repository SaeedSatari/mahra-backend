package com.mahra.seller.application;

import com.mahra.seller.SellerAccess;
import com.mahra.seller.SellerDirectory;
import com.mahra.seller.SellerSummary;
import com.mahra.seller.domain.OrganizationStatus;
import com.mahra.seller.domain.SellerOrganization;
import com.mahra.seller.domain.SellerOrganizationRepository;
import com.mahra.seller.domain.StaffMembershipRepository;
import com.mahra.seller.domain.Store;
import com.mahra.seller.domain.StoreRepository;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class SellerDirectoryService implements SellerDirectory {
    private final SellerOrganizationRepository organizations;
    private final StoreRepository stores;
    private final StaffMembershipRepository staff;

    SellerDirectoryService(SellerOrganizationRepository organizations, StoreRepository stores,
                           StaffMembershipRepository staff) {
        this.organizations = organizations;
        this.stores = stores;
        this.staff = staff;
    }

    @Override
    public Optional<SellerAccess> accessOf(UUID organizationId, UUID userId) {
        return organizations.findById(organizationId).flatMap(org -> {
            boolean active = org.status() == OrganizationStatus.ACTIVE;
            if (org.ownerUserId().equals(userId)) {
                return Optional.of(new SellerAccess("OWNER", active));
            }
            return staff.findByOrganizationIdAndUserId(organizationId, userId)
                    .map(m -> new SellerAccess(m.staffRole().name(), active));
        });
    }

    @Override
    public Optional<SellerSummary> summary(UUID organizationId) {
        return Optional.ofNullable(summaries(java.util.List.of(organizationId)).get(organizationId));
    }

    @Override
    public Map<UUID, SellerSummary> summaries(Collection<UUID> organizationIds) {
        Map<UUID, SellerSummary> result = new HashMap<>();
        if (organizationIds.isEmpty()) {
            return result;
        }
        Map<UUID, Store> storeByOrg = stores.findByOrganizationIdIn(organizationIds).stream()
                .collect(Collectors.toMap(Store::organizationId, Function.identity()));
        for (SellerOrganization o : organizations.findByIdIn(organizationIds)) {
            Store s = storeByOrg.get(o.id());
            result.put(o.id(), new SellerSummary(o.id(), o.displayName(), o.type().name(),
                    o.verificationLevel().name(), s == null ? null : s.slug(), o.status() == OrganizationStatus.ACTIVE));
        }
        return result;
    }
}
