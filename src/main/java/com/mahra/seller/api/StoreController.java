package com.mahra.seller.api;

import com.mahra.seller.application.SellerService;
import com.mahra.seller.application.SellerViews.PublicStoreView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stores")
@Tag(name = "Stores")
class StoreController {
    private final SellerService sellers;

    StoreController(SellerService sellers) {
        this.sellers = sellers;
    }

    @GetMapping("/{slug}")
    @Operation(summary = "Public storefront profile",
            description = "Seller verification describes the seller only; it does not certify any carpet's authenticity.")
    PublicStoreView bySlug(@PathVariable String slug) {
        return sellers.publicStore(slug);
    }
}
