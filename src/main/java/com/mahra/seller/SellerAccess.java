package com.mahra.seller;

import java.util.Set;

/** What a user may do in an organization. accessLevel is OWNER or a staff role name. */
public record SellerAccess(String accessLevel, boolean organizationActive) {
    private static final Set<String> CATALOG_LEVELS = Set.of("OWNER", "MANAGER", "CATALOG_EDITOR");

    public boolean canManageCatalog() {
        return organizationActive && CATALOG_LEVELS.contains(accessLevel);
    }
}
