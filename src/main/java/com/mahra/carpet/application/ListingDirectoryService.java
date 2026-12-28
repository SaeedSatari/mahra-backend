package com.mahra.carpet.application;

import com.mahra.carpet.ListingDirectory;
import com.mahra.carpet.ListingInfo;
import com.mahra.carpet.ListingSnapshot;
import com.mahra.carpet.domain.CarpetListing;
import com.mahra.carpet.domain.CarpetListingRepository;
import com.mahra.carpet.domain.ClaimStatus;
import com.mahra.carpet.domain.ListingClaim;
import com.mahra.carpet.domain.ListingMedia;
import com.mahra.carpet.domain.ListingStatus;
import com.mahra.carpet.domain.RefValue;
import com.mahra.carpet.domain.ReferenceCategory;
import com.mahra.carpet.domain.Specification;
import com.mahra.shared.domain.PageQuery;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class ListingDirectoryService implements ListingDirectory {
    private final CarpetListingRepository listings;
    private final ReferenceDataService refs;

    ListingDirectoryService(CarpetListingRepository listings, ReferenceDataService refs) {
        this.listings = listings;
        this.refs = refs;
    }

    @Override
    public Optional<ListingInfo> info(UUID listingId) {
        return listings.findById(listingId)
                .map(l -> new ListingInfo(l.id(), l.sellerOrganizationId(), l.status().name()));
    }

    @Override
    public Optional<ListingSnapshot> snapshot(UUID listingId) {
        return listings.findById(listingId).map(this::toSnapshot);
    }

    @Override
    public List<UUID> approvedListingIdsOf(UUID organizationId) {
        return listings.findIdsByOrganizationAndStatus(organizationId, ListingStatus.APPROVED);
    }

    @Override
    public List<UUID> approvedListingIds(int page, int size) {
        return listings.findByStatus(ListingStatus.APPROVED, new PageQuery(page, size)).items().stream()
                .map(CarpetListing::id).toList();
    }

    private ListingSnapshot toSnapshot(CarpetListing l) {
        Specification s = l.specification();
        BigDecimal area = (s.widthCm() == null || s.lengthCm() == null) ? null
                : s.widthCm().multiply(s.lengthCm()).divide(BigDecimal.valueOf(10000), 3, RoundingMode.HALF_UP);
        Map<String, String> verified = new LinkedHashMap<>();
        for (ListingClaim c : l.claims().values()) {
            if (c.status() == ClaimStatus.DOCUMENT_VERIFIED || c.status() == ClaimStatus.EXPERT_VERIFIED) {
                verified.put(c.attribute().name(), c.status().name());
            }
        }
        ListingMedia primary = l.primaryImage();

        Map<ReferenceCategory, Map<String, RefValue>> names = new HashMap<>();
        List<String> text = new ArrayList<>();
        text.add(l.title());
        text.add(l.description());
        text.add(s.city());
        text.add(s.weavingArea());
        text.add(s.patternNote());
        text.add(s.motif());
        addNames(text, names, ReferenceCategory.CARPET_TYPE, l.carpetTypeCode());
        addNames(text, names, ReferenceCategory.REGION, s.regionCode());
        addNames(text, names, ReferenceCategory.DESIGN, s.designCode());
        addNames(text, names, ReferenceCategory.MATERIAL, s.pileMaterial());
        addNames(text, names, ReferenceCategory.MATERIAL, s.warpMaterial());
        addNames(text, names, ReferenceCategory.MATERIAL, s.weftMaterial());
        addNames(text, names, ReferenceCategory.CONDITION, s.conditionCode());
        addNames(text, names, ReferenceCategory.KNOT_TYPE, s.knotType());
        l.dominantColors().forEach(c -> addNames(text, names, ReferenceCategory.COLOR, c));
        l.secondaryColors().forEach(c -> addNames(text, names, ReferenceCategory.COLOR, c));
        String searchText = String.join(" ", text.stream().filter(t -> t != null && !t.isBlank()).toList());

        return new ListingSnapshot(l.id(), l.sellerOrganizationId(), l.status().name(), l.title(),
                l.carpetTypeCode(), s.regionCode(), s.city(), s.designCode(), s.pileMaterial(), s.conditionCode(),
                s.widthCm(), s.lengthCm(), area, s.productionYearFrom(), s.productionYearTo(), l.priceAmount(),
                l.currency(), l.dominantColors(), l.secondaryColors(), verified,
                primary == null ? null : primary.mediaId(), l.publishedAt(), searchText);
    }

    private void addNames(List<String> text, Map<ReferenceCategory, Map<String, RefValue>> cache,
                          ReferenceCategory category, String code) {
        if (code == null) {
            return;
        }
        Map<String, RefValue> byCode = cache.computeIfAbsent(category, c -> {
            Map<String, RefValue> m = new HashMap<>();
            refs.list(c).forEach(v -> m.put(v.code(), v));
            return m;
        });
        RefValue v = byCode.get(code);
        if (v != null) {
            text.add(v.nameFa());
            text.add(v.nameEn());
        }
    }
}
