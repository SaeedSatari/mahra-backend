package com.mahra.carpet.api;

import com.mahra.carpet.api.ListingRequests.ListingRequest;
import com.mahra.carpet.application.ListingMediaService;
import com.mahra.carpet.application.ListingModerationService;
import com.mahra.carpet.application.ListingService;
import com.mahra.carpet.application.ListingViews.ListingSummary;
import com.mahra.carpet.application.ListingViews.ListingView;
import com.mahra.carpet.domain.ClaimAttribute;
import com.mahra.carpet.domain.ClaimStatus;
import com.mahra.carpet.domain.ListingStatus;
import com.mahra.carpet.domain.MediaRole;
import com.mahra.shared.domain.PageQuery;
import com.mahra.shared.domain.PageResult;
import com.mahra.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Carpet listings")
class CarpetListingController {
    private final ListingService listings;
    private final ListingMediaService media;
    private final ListingModerationService moderation;

    CarpetListingController(ListingService listings, ListingMediaService media, ListingModerationService moderation) {
        this.listings = listings;
        this.media = media;
        this.moderation = moderation;
    }

    record PriceRequest(@NotNull @DecimalMin(value = "0.0", inclusive = false) @Digits(integer = 15, fraction = 4) BigDecimal amount,
                        @NotBlank @Pattern(regexp = "^[A-Z]{3}$") String currency) {}

    record AttachMediaRequest(@NotNull UUID mediaId, @NotNull MediaRole role) {}

    record OrderRequest(@NotEmpty @Size(max = 30) List<UUID> mediaIds) {}

    record EvidenceRequest(@NotNull UUID mediaId) {}

    record VerificationRequest(@NotNull ClaimStatus status, @Size(max = 500) String note) {}

    // ---- seller side

    @PostMapping("/seller-organizations/{orgId}/carpet-listings")
    @ResponseStatus(HttpStatus.CREATED)
    ListingView create(@PathVariable UUID orgId, @Valid @RequestBody ListingRequest r) {
        return listings.create(CurrentUser.id(), orgId, r.toDomain());
    }

    @GetMapping("/seller-organizations/{orgId}/carpet-listings")
    PageResult<ListingSummary> listForOrganization(@PathVariable UUID orgId,
                                                   @RequestParam(required = false) ListingStatus status,
                                                   @RequestParam(required = false) Integer page,
                                                   @RequestParam(required = false) Integer size) {
        return listings.listForOrganization(CurrentUser.id(), orgId, status, PageQuery.of(page, size));
    }

    @PutMapping("/carpet-listings/{id}")
    @Operation(summary = "Replace the listing details (DRAFT or REJECTED only)")
    ListingView update(@PathVariable UUID id, @Valid @RequestBody ListingRequest r) {
        return listings.update(CurrentUser.id(), id, r.toDomain());
    }

    @PatchMapping("/carpet-listings/{id}/price")
    ListingView changePrice(@PathVariable UUID id, @Valid @RequestBody PriceRequest r) {
        return listings.changePrice(CurrentUser.id(), id, r.amount(), r.currency());
    }

    @PostMapping("/carpet-listings/{id}/submit")
    ListingView submit(@PathVariable UUID id) {
        return listings.submit(CurrentUser.id(), id);
    }

    @PostMapping("/carpet-listings/{id}/withdraw")
    ListingView withdraw(@PathVariable UUID id) {
        return listings.withdraw(CurrentUser.id(), id);
    }

    @PostMapping("/carpet-listings/{id}/unpublish")
    ListingView unpublish(@PathVariable UUID id) {
        return listings.unpublish(CurrentUser.id(), id);
    }

    @PostMapping("/carpet-listings/{id}/archive")
    ListingView archive(@PathVariable UUID id) {
        return listings.archive(CurrentUser.id(), id);
    }

    // ---- public / mixed

    @GetMapping("/carpet-listings")
    @Operation(summary = "Approved listings, newest first (full search and filters arrive in the next increment)")
    PageResult<ListingSummary> listApproved(@RequestParam(required = false) Integer page,
                                            @RequestParam(required = false) Integer size) {
        return listings.listApproved(PageQuery.of(page, size));
    }

    @GetMapping("/carpet-listings/{id}")
    @Operation(summary = "Approved listings are public; others are visible to the owning organization and admins")
    ListingView get(@PathVariable UUID id) {
        return listings.get(id, CurrentUser.optionalId(), CurrentUser.optionalRoles());
    }

    // ---- media and evidence

    @PostMapping("/carpet-listings/{id}/media")
    @ResponseStatus(HttpStatus.CREATED)
    ListingView attachMedia(@PathVariable UUID id, @Valid @RequestBody AttachMediaRequest r) {
        return media.attach(CurrentUser.id(), id, r.mediaId(), r.role());
    }

    @PutMapping("/carpet-listings/{id}/media/order")
    ListingView reorder(@PathVariable UUID id, @Valid @RequestBody OrderRequest r) {
        return media.reorder(CurrentUser.id(), id, r.mediaIds());
    }

    @PutMapping("/carpet-listings/{id}/media/{mediaId}/primary")
    ListingView setPrimary(@PathVariable UUID id, @PathVariable UUID mediaId) {
        return media.setPrimary(CurrentUser.id(), id, mediaId);
    }

    @DeleteMapping("/carpet-listings/{id}/media/{mediaId}")
    ListingView detachMedia(@PathVariable UUID id, @PathVariable UUID mediaId) {
        return media.detach(CurrentUser.id(), id, mediaId);
    }

    @PutMapping("/carpet-listings/{id}/claims/{attribute}/evidence")
    @Operation(summary = "Link an attached supporting document to a declared claim")
    ListingView attachEvidence(@PathVariable UUID id, @PathVariable ClaimAttribute attribute,
                               @Valid @RequestBody EvidenceRequest r) {
        return media.attachEvidence(CurrentUser.id(), id, attribute, r.mediaId());
    }

    @PutMapping("/carpet-listings/{id}/claims/{attribute}/verification")
    @Operation(summary = "Verify a claim. DOCUMENT_VERIFIED needs an admin; EXPERT_VERIFIED needs an expert.")
    ListingView verify(@PathVariable UUID id, @PathVariable ClaimAttribute attribute,
                       @Valid @RequestBody VerificationRequest r) {
        return moderation.verifyClaim(CurrentUser.id(), CurrentUser.roles(), id, attribute, r.status(), r.note());
    }
}
