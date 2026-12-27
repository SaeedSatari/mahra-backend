package com.mahra.carpet.application;

import com.mahra.seller.SellerAccess;
import com.mahra.seller.SellerDirectory;
import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Object-level authorization. Strangers see NOT_FOUND so listing and organization ids cannot be probed. */
@Component
class ListingAccess {
    private final SellerDirectory sellers;

    ListingAccess(SellerDirectory sellers) {
        this.sellers = sellers;
    }

    SellerAccess requireCatalogAccess(UUID organizationId, UUID userId) {
        SellerAccess access = sellers.accessOf(organizationId, userId).orElseThrow(ListingAccess::notFound);
        if (!access.organizationActive()) {
            throw new MahraException(ErrorType.FORBIDDEN, "ORGANIZATION_SUSPENDED", "This seller account is suspended.");
        }
        if (!access.canManageCatalog()) {
            throw new MahraException(ErrorType.FORBIDDEN, "FORBIDDEN", "Your role cannot manage the catalog.");
        }
        return access;
    }

    boolean isMember(UUID organizationId, UUID userId) {
        return sellers.accessOf(organizationId, userId).isPresent();
    }

    void requireMember(UUID organizationId, UUID userId) {
        if (!isMember(organizationId, userId)) {
            throw notFound();
        }
    }

    static boolean isPrivileged(Set<String> roles) {
        return roles.contains("ADMIN") || roles.contains("SUPER_ADMIN");
    }

    static MahraException notFound() {
        return new MahraException(ErrorType.NOT_FOUND, "NOT_FOUND", "Resource not found.");
    }
}
