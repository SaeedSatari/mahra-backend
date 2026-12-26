package com.mahra.seller.api;

import com.mahra.seller.application.SellerService;
import com.mahra.seller.application.SellerViews.OrganizationView;
import com.mahra.seller.domain.VerificationLevel;
import com.mahra.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Restricted to ADMIN / SUPER_ADMIN by SecurityConfig. */
@RestController
@RequestMapping("/api/v1/admin/seller-organizations")
@Tag(name = "Administration")
class SellerAdminController {
    private final SellerService sellers;

    SellerAdminController(SellerService sellers) {
        this.sellers = sellers;
    }

    record VerificationRequest(@NotNull VerificationLevel level) {}

    @PutMapping("/{orgId}/verification")
    OrganizationView verify(@PathVariable UUID orgId, @Valid @RequestBody VerificationRequest r) {
        return sellers.setVerification(CurrentUser.id(), orgId, r.level());
    }
}
