package com.mahra.seller.application;

import com.mahra.seller.domain.OrganizationStatus;
import com.mahra.seller.domain.SellerOrganization;
import com.mahra.seller.domain.SellerType;
import com.mahra.seller.domain.StaffRole;
import com.mahra.seller.domain.Store;
import com.mahra.seller.domain.VerificationLevel;
import java.math.BigDecimal;
import java.util.UUID;

/** Read models returned by the application layer. */
public final class SellerViews {
    private SellerViews() {}

    /** OWNER or a staff role name. */
    public record OrganizationView(UUID id, SellerType type, String legalName, String displayName,
                                   VerificationLevel verificationLevel, OrganizationStatus status,
                                   String contactEmail, String contactPhone, String myAccess, StoreView store) {
        static OrganizationView of(SellerOrganization o, Store s, String access) {
            return new OrganizationView(o.id(), o.type(), o.legalName(), o.displayName(), o.verificationLevel(),
                    o.status(), o.contactEmail(), o.contactPhone(), access, s == null ? null : StoreView.of(s));
        }
    }

    public record StoreView(String slug, String name, String description, String addressLine, String city,
                            String province, String country, BigDecimal latitude, BigDecimal longitude) {
        static StoreView of(Store s) {
            return new StoreView(s.slug(), s.name(), s.description(), s.addressLine(), s.city(), s.province(),
                    s.country(), s.latitude(), s.longitude());
        }
    }

    /** Only fields safe for anonymous visitors. Legal name and contact details are never included. */
    public record PublicStoreView(String slug, String name, String description, String city, String province,
                                  String country, String sellerName, SellerType sellerType,
                                  VerificationLevel verificationLevel) {}

    public record StaffView(UUID userId, String email, String fullName, StaffRole role) {}
}
