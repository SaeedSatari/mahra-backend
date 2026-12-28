package com.mahra.search.api;

import com.mahra.search.application.RecentlyViewedService;
import com.mahra.search.application.SearchService;
import com.mahra.search.application.SearchViews.SearchHit;
import com.mahra.search.application.SearchViews.SearchResult;
import com.mahra.search.domain.SearchCriteria;
import com.mahra.search.domain.SearchSort;
import com.mahra.shared.domain.PageQuery;
import com.mahra.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/marketplace")
@Tag(name = "Marketplace")
class MarketplaceController {
    private final SearchService search;
    private final RecentlyViewedService recentlyViewed;

    MarketplaceController(SearchService search, RecentlyViewedService recentlyViewed) {
        this.search = search;
        this.recentlyViewed = recentlyViewed;
    }

    @GetMapping("/search")
    @Operation(summary = "Search approved listings",
            description = "Text search works in Persian and English. List parameters accept repeated or "
                    + "comma-separated values. Price filters and price sorting require `currency`. "
                    + "expertVerified/documentVerified take claim attributes such as DIMENSIONS or REGION. "
                    + "By default only available carpets are returned (availableOnly=false includes reserved and sold).")
    SearchResult search(@RequestParam(required = false) String q,
                        @RequestParam(required = false) List<String> region,
                        @RequestParam(required = false) String city,
                        @RequestParam(required = false) List<String> design,
                        @RequestParam(required = false) List<String> carpetType,
                        @RequestParam(required = false) List<String> condition,
                        @RequestParam(required = false) List<String> pileMaterial,
                        @RequestParam(required = false) List<String> color,
                        @RequestParam(required = false) String currency,
                        @RequestParam(required = false) BigDecimal priceMin,
                        @RequestParam(required = false) BigDecimal priceMax,
                        @RequestParam(required = false) BigDecimal areaMin,
                        @RequestParam(required = false) BigDecimal areaMax,
                        @RequestParam(required = false) BigDecimal widthMin,
                        @RequestParam(required = false) BigDecimal widthMax,
                        @RequestParam(required = false) BigDecimal lengthMin,
                        @RequestParam(required = false) BigDecimal lengthMax,
                        @RequestParam(required = false) Integer yearFrom,
                        @RequestParam(required = false) Integer yearTo,
                        @RequestParam(required = false) List<String> sellerVerification,
                        @RequestParam(required = false) List<String> expertVerified,
                        @RequestParam(required = false) List<String> documentVerified,
                        @RequestParam(defaultValue = "true") boolean availableOnly,
                        @RequestParam(required = false) SearchSort sort,
                        @RequestParam(defaultValue = "false") boolean facets,
                        @RequestParam(required = false) Integer page,
                        @RequestParam(required = false) Integer size) {
        SearchCriteria criteria = new SearchCriteria(q, region, city, design, carpetType, condition, pileMaterial,
                color, currency, priceMin, priceMax, areaMin, areaMax, widthMin, widthMax, lengthMin, lengthMax,
                yearFrom, yearTo, sellerVerification, expertVerified, documentVerified, availableOnly, sort);
        return search.search(criteria, PageQuery.of(page, size), facets);
    }

    @GetMapping("/featured")
    List<SearchHit> featured() {
        return search.featured();
    }

    @GetMapping("/listings/{id}/related")
    List<SearchHit> related(@PathVariable UUID id) {
        return search.related(id);
    }

    @GetMapping("/recently-viewed")
    List<SearchHit> recentlyViewed() {
        return recentlyViewed.list(CurrentUser.id());
    }

    @PostMapping("/recently-viewed/{listingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markViewed(@PathVariable UUID listingId) {
        recentlyViewed.record(CurrentUser.id(), listingId);
    }
}
