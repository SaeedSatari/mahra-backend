package com.mahra.carpet.domain;

import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKey;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Aggregate root for a carpet listing. Enforces: moderation state machine, price/currency rules, the claim
 * verification rules (a seller can never create a verified claim), and media invariants.
 */
@Entity
@Table(name = "carpet_listings")
public class CarpetListing {
    public static final int MAX_MEDIA = 30;

    @Id
    private UUID id;
    private UUID sellerOrganizationId;
    private UUID createdByUserId;
    private String title;
    private String description;
    private String carpetTypeCode;
    @Enumerated(EnumType.STRING)
    private SaleType saleType;
    @Enumerated(EnumType.STRING)
    private ListingStatus status;
    private String rejectionReason;
    private BigDecimal priceAmount;
    private String currency;
    private String regionCode;
    private String city;
    private String weavingArea;
    private String designCode;
    private String patternNote;
    private String motif;
    private String pileMaterial;
    private String warpMaterial;
    private String weftMaterial;
    private String knotType;
    private Integer knotDensityRaj;
    private Integer knotsPerDm2;
    private BigDecimal widthCm;
    private BigDecimal lengthCm;
    @Column(name = "area_m2", insertable = false, updatable = false)
    private BigDecimal areaM2;
    private Integer productionYearFrom;
    private Integer productionYearTo;
    private Integer naturalDyePercent;
    private Boolean handmade;
    private String conditionCode;
    private String damageNotes;
    private String restorationNotes;
    private String provenance;
    private String authenticityStatement;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant publishedAt;
    @Version
    private Long version;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "carpet_listing_dominant_colors", joinColumns = @JoinColumn(name = "listing_id"))
    @Column(name = "color_code")
    private Set<String> dominantColors = new LinkedHashSet<>();

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "carpet_listing_secondary_colors", joinColumns = @JoinColumn(name = "listing_id"))
    @Column(name = "color_code")
    private Set<String> secondaryColors = new LinkedHashSet<>();

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JoinColumn(name = "listing_id", nullable = false)
    @MapKey(name = "attribute")
    private Map<ClaimAttribute, ListingClaim> claims = new HashMap<>();

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JoinColumn(name = "listing_id", nullable = false)
    @OrderBy("position ASC")
    private List<ListingMedia> media = new ArrayList<>();

    protected CarpetListing() {}

    // ------------------------------------------------------------------ creation and editing

    public static CarpetListing createDraft(UUID sellerOrganizationId, UUID createdByUserId, ListingDetails details,
                                            int currencyMinorUnits, Instant now) {
        CarpetListing l = new CarpetListing();
        l.id = UUID.randomUUID();
        l.sellerOrganizationId = sellerOrganizationId;
        l.createdByUserId = createdByUserId;
        l.status = ListingStatus.DRAFT;
        l.createdAt = now;
        l.apply(details, currencyMinorUnits, now);
        return l;
    }

    /** Full replacement of the seller-editable data. Allowed only while DRAFT or REJECTED. */
    public void updateDetails(ListingDetails details, int currencyMinorUnits, Instant now) {
        requireEditable();
        apply(details, currencyMinorUnits, now);
    }

    /** A price change does not alter what is being claimed about the carpet, so it is allowed on live listings. */
    public void changePrice(BigDecimal amount, String currency, int currencyMinorUnits, Instant now) {
        if (status == ListingStatus.SUBMITTED || status == ListingStatus.ARCHIVED) {
            throw new MahraException(ErrorType.CONFLICT, "LISTING_NOT_EDITABLE",
                    "The price cannot be changed while the listing is " + status + ".");
        }
        validatePrice(amount, currency, currencyMinorUnits);
        this.priceAmount = amount;
        this.currency = currency;
        touch(now);
    }

    private void apply(ListingDetails d, int minorUnits, Instant now) {
        validatePrice(d.priceAmount(), d.currency(), minorUnits);
        Specification s = d.specification() == null ? Specification.empty() : d.specification();
        if (s.productionYearFrom() != null && s.productionYearTo() != null
                && s.productionYearFrom() > s.productionYearTo()) {
            throw new MahraException(ErrorType.VALIDATION, "INVALID_PRODUCTION_PERIOD",
                    "productionYearFrom must not be after productionYearTo.");
        }
        Map<ClaimAttribute, String> before = claimValues();
        this.title = d.title().trim();
        this.description = d.description();
        this.carpetTypeCode = d.carpetTypeCode();
        this.saleType = d.saleType() == null ? SaleType.DIRECT : d.saleType();
        this.priceAmount = d.priceAmount();
        this.currency = d.currency();
        this.regionCode = s.regionCode();
        this.city = s.city();
        this.weavingArea = s.weavingArea();
        this.designCode = s.designCode();
        this.patternNote = s.patternNote();
        this.motif = s.motif();
        this.pileMaterial = s.pileMaterial();
        this.warpMaterial = s.warpMaterial();
        this.weftMaterial = s.weftMaterial();
        this.knotType = s.knotType();
        this.knotDensityRaj = s.knotDensityRaj();
        this.knotsPerDm2 = s.knotsPerDm2();
        this.widthCm = s.widthCm();
        this.lengthCm = s.lengthCm();
        this.productionYearFrom = s.productionYearFrom();
        this.productionYearTo = s.productionYearTo();
        this.naturalDyePercent = s.naturalDyePercent();
        this.handmade = s.handmade();
        this.conditionCode = s.conditionCode();
        this.damageNotes = s.damageNotes();
        this.restorationNotes = s.restorationNotes();
        this.provenance = s.provenance();
        this.authenticityStatement = s.authenticityStatement();
        this.dominantColors.clear();
        if (d.dominantColors() != null) {
            this.dominantColors.addAll(d.dominantColors());
        }
        this.secondaryColors.clear();
        if (d.secondaryColors() != null) {
            this.secondaryColors.addAll(d.secondaryColors());
        }
        reconcileClaims(before, claimValues(), now);
        touch(now);
    }

    private static void validatePrice(BigDecimal amount, String currency, int minorUnits) {
        if ((amount == null) != (currency == null)) {
            throw new MahraException(ErrorType.VALIDATION, "INVALID_PRICE",
                    "priceAmount and currency must be provided together.");
        }
        if (amount == null) {
            return;
        }
        if (amount.signum() <= 0) {
            throw new MahraException(ErrorType.VALIDATION, "INVALID_PRICE", "The price must be greater than zero.");
        }
        if (amount.stripTrailingZeros().scale() > minorUnits) {
            throw new MahraException(ErrorType.VALIDATION, "INVALID_PRICE_PRECISION",
                    currency + " allows at most " + minorUnits + " decimal places.");
        }
    }

    // ------------------------------------------------------------------ claims (verification model)

    /** Compares declared values before and after an edit: new or changed values become SELLER_DECLARED again. */
    private void reconcileClaims(Map<ClaimAttribute, String> before, Map<ClaimAttribute, String> after, Instant now) {
        for (ClaimAttribute attribute : ClaimAttribute.values()) {
            String newValue = after.get(attribute);
            ListingClaim existing = claims.get(attribute);
            if (newValue == null) {
                if (existing != null) {
                    claims.remove(attribute);
                }
            } else if (existing == null) {
                claims.put(attribute, ListingClaim.declared(attribute, now));
            } else if (!Objects.equals(before.get(attribute), newValue)) {
                existing.declare(now);
            }
        }
    }

    private Map<ClaimAttribute, String> claimValues() {
        Map<ClaimAttribute, String> m = new EnumMap<>(ClaimAttribute.class);
        put(m, ClaimAttribute.REGION, regionCode, city, weavingArea);
        put(m, ClaimAttribute.DESIGN, designCode, patternNote, motif);
        put(m, ClaimAttribute.PILE_MATERIAL, pileMaterial);
        put(m, ClaimAttribute.WARP_MATERIAL, warpMaterial);
        put(m, ClaimAttribute.WEFT_MATERIAL, weftMaterial);
        put(m, ClaimAttribute.KNOT_DENSITY, knotType, knotDensityRaj, knotsPerDm2);
        put(m, ClaimAttribute.DIMENSIONS, plain(widthCm), plain(lengthCm));
        put(m, ClaimAttribute.AGE, productionYearFrom, productionYearTo);
        put(m, ClaimAttribute.NATURAL_DYES, naturalDyePercent);
        put(m, ClaimAttribute.HANDMADE, handmade);
        put(m, ClaimAttribute.CONDITION, conditionCode, damageNotes, restorationNotes);
        put(m, ClaimAttribute.PROVENANCE, provenance);
        put(m, ClaimAttribute.AUTHENTICITY, authenticityStatement);
        return m;
    }

    private static void put(Map<ClaimAttribute, String> m, ClaimAttribute attribute, Object... parts) {
        boolean any = Arrays.stream(parts).anyMatch(p -> p != null && !p.toString().isBlank());
        if (any) {
            m.put(attribute, Arrays.stream(parts).map(p -> p == null ? "" : p.toString().trim())
                    .collect(Collectors.joining("|")));
        }
    }

    private static String plain(BigDecimal d) {
        return d == null ? null : d.stripTrailingZeros().toPlainString();
    }

    /** Links an uploaded supporting document (already attached to this listing) to a declared claim. */
    public void attachEvidence(ClaimAttribute attribute, UUID mediaId, Instant now) {
        requireEditable();
        ListingClaim claim = claims.get(attribute);
        if (claim == null) {
            throw new MahraException(ErrorType.UNPROCESSABLE, "CLAIM_NOT_DECLARED",
                    "Provide a value for " + attribute + " before attaching evidence.");
        }
        boolean isDocumentOfThisListing = media.stream()
                .anyMatch(m -> m.mediaId().equals(mediaId) && m.role().isDocument());
        if (!isDocumentOfThisListing) {
            throw new MahraException(ErrorType.UNPROCESSABLE, "EVIDENCE_NOT_ATTACHED",
                    "Attach the document to the listing (role DOCUMENT or EXPERT_REPORT) first.");
        }
        claim.setEvidence(mediaId);
        touch(now);
    }

    /**
     * Upgrades or downgrades a claim. DOCUMENT_VERIFIED needs an administrator and attached evidence;
     * EXPERT_VERIFIED needs an expert. Sellers are never verifiers, so a seller statement can not become a fact.
     */
    public void verifyClaim(ClaimAttribute attribute, ClaimStatus target, Set<VerifierRole> verifierRoles,
                            UUID verifierId, String note, Instant now) {
        if (status != ListingStatus.SUBMITTED && status != ListingStatus.APPROVED) {
            throw new MahraException(ErrorType.CONFLICT, "INVALID_STATE",
                    "Claims can only be verified on submitted or approved listings.");
        }
        ListingClaim claim = claims.get(attribute);
        if (claim == null) {
            throw new MahraException(ErrorType.UNPROCESSABLE, "CLAIM_NOT_DECLARED",
                    "The seller has not declared a value for " + attribute + ".");
        }
        switch (target) {
            case DOCUMENT_VERIFIED -> {
                requireVerifier(verifierRoles, VerifierRole.ADMIN, "Only an administrator can verify against documents.");
                if (claim.evidenceMediaId() == null) {
                    throw new MahraException(ErrorType.UNPROCESSABLE, "EVIDENCE_REQUIRED",
                            "Document verification requires supporting evidence on the claim.");
                }
            }
            case EXPERT_VERIFIED ->
                requireVerifier(verifierRoles, VerifierRole.EXPERT, "Only an expert can set expert verification.");
            case SELLER_DECLARED -> {
                if (verifierRoles.isEmpty()) {
                    throw new MahraException(ErrorType.FORBIDDEN, "FORBIDDEN_VERIFICATION", "Not allowed.");
                }
            }
            default -> throw new MahraException(ErrorType.VALIDATION, "INVALID_CLAIM_STATUS",
                    "Target status must be SELLER_DECLARED, DOCUMENT_VERIFIED or EXPERT_VERIFIED.");
        }
        claim.verify(target, verifierId, note, now);
        touch(now);
    }

    private static void requireVerifier(Set<VerifierRole> roles, VerifierRole needed, String message) {
        if (!roles.contains(needed)) {
            throw new MahraException(ErrorType.FORBIDDEN, "FORBIDDEN_VERIFICATION", message);
        }
    }

    public ClaimStatus claimStatus(ClaimAttribute attribute) {
        ListingClaim c = claims.get(attribute);
        return c == null ? ClaimStatus.UNVERIFIED : c.status();
    }

    // ------------------------------------------------------------------ media

    public void attachMedia(UUID mediaId, MediaRole role, Instant now) {
        requireEditable();
        if (media.size() >= MAX_MEDIA) {
            throw new MahraException(ErrorType.UNPROCESSABLE, "MEDIA_LIMIT", "A listing can have at most " + MAX_MEDIA + " files.");
        }
        if (media.stream().anyMatch(m -> m.mediaId().equals(mediaId))) {
            throw new MahraException(ErrorType.CONFLICT, "MEDIA_ALREADY_ATTACHED", "This file is already on the listing.");
        }
        int position = media.stream().mapToInt(ListingMedia::position).max().orElse(-1) + 1;
        boolean becomesPrimary = !role.isDocument() && media.stream().noneMatch(ListingMedia::isPrimaryImage);
        media.add(ListingMedia.of(mediaId, role, position, becomesPrimary, now));
        touch(now);
    }

    public void detachMedia(UUID mediaId, Instant now) {
        requireEditable();
        ListingMedia target = media.stream().filter(m -> m.mediaId().equals(mediaId)).findFirst()
                .orElseThrow(() -> new MahraException(ErrorType.NOT_FOUND, "NOT_FOUND", "Resource not found."));
        media.remove(target);
        claims.values().forEach(c -> {
            if (mediaId.equals(c.evidenceMediaId())) {
                c.clearEvidence();
            }
        });
        if (target.isPrimaryImage()) {
            media.stream().filter(m -> !m.role().isDocument()).findFirst().ifPresent(m -> m.setPrimaryImage(true));
        }
        touch(now);
    }

    public void setPrimary(UUID mediaId, Instant now) {
        requireEditable();
        ListingMedia target = media.stream().filter(m -> m.mediaId().equals(mediaId)).findFirst()
                .orElseThrow(() -> new MahraException(ErrorType.NOT_FOUND, "NOT_FOUND", "Resource not found."));
        if (target.role().isDocument()) {
            throw new MahraException(ErrorType.UNPROCESSABLE, "NOT_AN_IMAGE", "Only an image can be the primary image.");
        }
        media.forEach(m -> m.setPrimaryImage(m == target));
        touch(now);
    }

    public void reorderMedia(List<UUID> orderedMediaIds, Instant now) {
        requireEditable();
        Set<UUID> current = media.stream().map(ListingMedia::mediaId).collect(Collectors.toSet());
        if (orderedMediaIds.size() != current.size() || !current.equals(new HashSet<>(orderedMediaIds))) {
            throw new MahraException(ErrorType.UNPROCESSABLE, "INVALID_ORDER",
                    "The order must list every file of the listing exactly once.");
        }
        for (int i = 0; i < orderedMediaIds.size(); i++) {
            UUID id = orderedMediaIds.get(i);
            int position = i;
            media.stream().filter(m -> m.mediaId().equals(id)).forEach(m -> m.setPosition(position));
        }
        media.sort(java.util.Comparator.comparingInt(ListingMedia::position));
        touch(now);
    }

    // ------------------------------------------------------------------ moderation lifecycle

    public void submit(Instant now) {
        List<String> missing = missingForSubmission();
        if (!missing.isEmpty()) {
            throw new MahraException(ErrorType.UNPROCESSABLE, "LISTING_INCOMPLETE",
                    "Missing required information: " + String.join(", ", missing));
        }
        transition(ListingStatus.SUBMITTED, now);
        this.rejectionReason = null;
    }

    public void approve(Instant now) {
        transition(ListingStatus.APPROVED, now);
        this.publishedAt = now;
        this.rejectionReason = null;
    }

    public void reject(String reason, Instant now) {
        if (reason == null || reason.isBlank()) {
            throw new MahraException(ErrorType.VALIDATION, "REASON_REQUIRED", "A rejection reason is required.");
        }
        transition(ListingStatus.REJECTED, now);
        this.rejectionReason = reason.trim();
    }

    public void withdraw(Instant now) {
        requireStatus(ListingStatus.SUBMITTED);
        transition(ListingStatus.DRAFT, now);
    }

    public void unpublish(Instant now) {
        requireStatus(ListingStatus.APPROVED);
        transition(ListingStatus.DRAFT, now);
        this.publishedAt = null;
    }

    public void archive(Instant now) {
        transition(ListingStatus.ARCHIVED, now);
        this.publishedAt = null;
    }

    private List<String> missingForSubmission() {
        List<String> missing = new ArrayList<>();
        if (description == null || description.isBlank()) missing.add("description");
        if (priceAmount == null) missing.add("price");
        if (regionCode == null) missing.add("specification.regionCode");
        if (pileMaterial == null) missing.add("specification.pileMaterial");
        if (widthCm == null || lengthCm == null) missing.add("specification.widthCm/lengthCm");
        if (conditionCode == null) missing.add("specification.conditionCode");
        if (media.stream().noneMatch(m -> m.isPrimaryImage())) missing.add("at least one image");
        return missing;
    }

    private void transition(ListingStatus target, Instant now) {
        if (!status.canTransitionTo(target)) {
            throw new MahraException(ErrorType.CONFLICT, "INVALID_TRANSITION",
                    "A " + status + " listing cannot become " + target + ".");
        }
        this.status = target;
        touch(now);
    }

    private void requireStatus(ListingStatus expected) {
        if (status != expected) {
            throw new MahraException(ErrorType.CONFLICT, "INVALID_TRANSITION",
                    "This action requires a " + expected + " listing, but it is " + status + ".");
        }
    }

    private void requireEditable() {
        if (status != ListingStatus.DRAFT && status != ListingStatus.REJECTED) {
            throw new MahraException(ErrorType.CONFLICT, "LISTING_NOT_EDITABLE",
                    "Only DRAFT or REJECTED listings can be edited. Unpublish or withdraw it first.");
        }
    }

    private void touch(Instant now) {
        this.updatedAt = now;
    }

    // ------------------------------------------------------------------ read access

    public UUID id() { return id; }
    public UUID sellerOrganizationId() { return sellerOrganizationId; }
    public UUID createdByUserId() { return createdByUserId; }
    public String title() { return title; }
    public String description() { return description; }
    public String carpetTypeCode() { return carpetTypeCode; }
    public SaleType saleType() { return saleType; }
    public ListingStatus status() { return status; }
    public String rejectionReason() { return rejectionReason; }
    public BigDecimal priceAmount() { return priceAmount; }
    public String currency() { return currency; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
    public Instant publishedAt() { return publishedAt; }
    public Set<String> dominantColors() { return Collections.unmodifiableSet(dominantColors); }
    public Set<String> secondaryColors() { return Collections.unmodifiableSet(secondaryColors); }
    public List<ListingMedia> media() { return Collections.unmodifiableList(media); }
    public Map<ClaimAttribute, ListingClaim> claims() { return Collections.unmodifiableMap(claims); }
    public String regionCode() { return regionCode; }
    public BigDecimal widthCm() { return widthCm; }
    public BigDecimal lengthCm() { return lengthCm; }

    public Specification specification() {
        return new Specification(regionCode, city, weavingArea, designCode, patternNote, motif, pileMaterial,
                warpMaterial, weftMaterial, knotType, knotDensityRaj, knotsPerDm2, widthCm, lengthCm,
                productionYearFrom, productionYearTo, naturalDyePercent, handmade, conditionCode, damageNotes,
                restorationNotes, provenance, authenticityStatement);
    }

    public ListingMedia primaryImage() {
        return media.stream().filter(ListingMedia::isPrimaryImage).findFirst().orElse(null);
    }
}
