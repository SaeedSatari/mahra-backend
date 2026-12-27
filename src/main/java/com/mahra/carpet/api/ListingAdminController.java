package com.mahra.carpet.api;

import com.mahra.carpet.application.ListingModerationService;
import com.mahra.carpet.application.ListingViews.ListingSummary;
import com.mahra.carpet.application.ListingViews.ListingView;
import com.mahra.carpet.domain.ListingStatus;
import com.mahra.shared.domain.PageQuery;
import com.mahra.shared.domain.PageResult;
import com.mahra.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Restricted to ADMIN / SUPER_ADMIN by SecurityConfig. */
@RestController
@RequestMapping("/api/v1/admin/carpet-listings")
@Tag(name = "Administration")
class ListingAdminController {
    private final ListingModerationService moderation;

    ListingAdminController(ListingModerationService moderation) {
        this.moderation = moderation;
    }

    record RejectRequest(@NotBlank @Size(max = 1000) String reason) {}

    @GetMapping
    PageResult<ListingSummary> queue(@RequestParam(defaultValue = "SUBMITTED") ListingStatus status,
                                     @RequestParam(required = false) Integer page,
                                     @RequestParam(required = false) Integer size) {
        return moderation.queue(status, PageQuery.of(page, size));
    }

    @PostMapping("/{id}/approve")
    ListingView approve(@PathVariable UUID id) {
        return moderation.approve(CurrentUser.id(), id);
    }

    @PostMapping("/{id}/reject")
    ListingView reject(@PathVariable UUID id, @Valid @RequestBody RejectRequest r) {
        return moderation.reject(CurrentUser.id(), id, r.reason());
    }
}
