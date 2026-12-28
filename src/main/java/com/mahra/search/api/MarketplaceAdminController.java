package com.mahra.search.api;

import com.mahra.search.application.MarketplaceAdminService;
import com.mahra.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Restricted to ADMIN / SUPER_ADMIN by SecurityConfig. */
@RestController
@RequestMapping("/api/v1/admin/marketplace")
@Tag(name = "Administration")
class MarketplaceAdminController {
    private final MarketplaceAdminService admin;

    MarketplaceAdminController(MarketplaceAdminService admin) {
        this.admin = admin;
    }

    record FeatureRequest(@Min(0) @Max(1000) Integer position, Instant featuredUntil) {}

    @PutMapping("/featured/{listingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void feature(@PathVariable UUID listingId, @Valid @RequestBody(required = false) FeatureRequest r) {
        admin.feature(CurrentUser.id(), listingId, r == null || r.position() == null ? 0 : r.position(),
                r == null ? null : r.featuredUntil());
    }

    @DeleteMapping("/featured/{listingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unfeature(@PathVariable UUID listingId) {
        admin.unfeature(CurrentUser.id(), listingId);
    }

    @PostMapping("/reindex")
    Map<String, Integer> reindex() {
        return Map.of("reindexed", admin.reindexAll(CurrentUser.id()));
    }
}
