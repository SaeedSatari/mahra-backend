package com.mahra.seller.application;

import com.mahra.seller.domain.SellerType;
import java.math.BigDecimal;

public final class SellerCommands {
    private SellerCommands() {}

    public record StoreDetails(String name, String description, String addressLine, String city, String province,
                               String country, BigDecimal latitude, BigDecimal longitude) {}

    public record RegisterSeller(SellerType type, String legalName, String displayName, String contactEmail,
                                 String contactPhone, String slug, StoreDetails store) {}

    public record UpdateProfile(String legalName, String displayName, String contactEmail, String contactPhone) {}
}
