package com.mahra.search;

import static org.assertj.core.api.Assertions.assertThat;

import com.mahra.support.CatalogTestSupport;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

class SearchIntegrationTest extends CatalogTestSupport {
    private static final String SEARCH = "/api/v1/marketplace/search?";

    private record Fixture(String tag, Seller s1, Seller s2, String a, String b, String c) {}

    @SuppressWarnings("unchecked")
    private Map<String, Object> body(String tag, String title, String region, String pile, Object price,
                                     String currency, int width, int length, String condition, List<String> dominant,
                                     List<String> secondary) {
        Map<String, Object> b = completeListingBody();
        b.put("title", title + " " + tag);
        b.put("priceAmount", price);
        b.put("currency", currency);
        b.put("dominantColors", dominant);
        b.put("secondaryColors", secondary);
        Map<String, Object> spec = (Map<String, Object>) b.get("specification");
        spec.put("regionCode", region);
        spec.put("pileMaterial", pile);
        spec.put("widthCm", width);
        spec.put("lengthCm", length);
        spec.put("conditionCode", condition);
        return b;
    }

    /** Three published listings sharing a unique text tag so tests can isolate them from other data. */
    private Fixture fixture() {
        String tag = "flt" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        Seller s1 = newSeller();
        Seller s2 = newSeller();
        String a = publishListing(s1, body(tag, "Carpet", "ISFAHAN", "WOOL", 1000000, "IRR", 200, 300, "MINT",
                List.of("RED"), List.of()));
        String b = publishListing(s2, body(tag, "Carpet", "TABRIZ", "SILK", 5000, "USD", 100, 150, "GOOD",
                List.of("BLUE"), List.of()));
        String c = publishListing(s1, body(tag, "Carpet", "KASHAN", "WOOL", 5000000, "IRR", 300, 400, "EXCELLENT",
                List.of("RED"), List.of("IVORY")));
        return new Fixture(tag, s1, s2, a, b, c);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> items(Map<String, Object> page) {
        return (List<Map<String, Object>>) page.get("items");
    }

    private Map<String, Object> search(String query) {
        var res = call(HttpMethod.GET, SEARCH + query, null, null);
        assertThat(res.getStatusCode()).as(query + " -> " + res.getBody()).isEqualTo(HttpStatus.OK);
        return res.getBody();
    }

    private List<String> ids(String query) {
        return items(search(query)).stream().map(m -> (String) m.get("listingId")).toList();
    }

    // ---------------------------------------------------------------- filters, sorting, paging

    @Test
    void filtersCombineAndSortingWorks() {
        Fixture f = fixture();
        String q = "q=" + f.tag();
        assertThat(ids(q)).containsExactly(f.c(), f.b(), f.a()); // newest first

        assertThat(ids(q + "&region=ISFAHAN")).containsExactly(f.a());
        assertThat(ids(q + "&region=ISFAHAN,TABRIZ")).containsExactlyInAnyOrder(f.a(), f.b());
        assertThat(ids(q + "&region=ISFAHAN&region=KASHAN")).containsExactlyInAnyOrder(f.a(), f.c());
        assertThat(ids(q + "&design=HERATI")).isEmpty();
        assertThat(ids(q + "&carpetType=NEW_HANDMADE")).hasSize(3);

        assertThat(ids(q + "&currency=IRR")).containsExactlyInAnyOrder(f.a(), f.c());
        assertThat(ids(q + "&currency=USD")).containsExactly(f.b());
        assertThat(ids(q + "&currency=IRR&priceMin=2000000")).containsExactly(f.c());
        assertThat(ids(q + "&currency=IRR&priceMax=2000000")).containsExactly(f.a());
        assertThat(ids(q + "&currency=IRR&priceMin=500000&priceMax=6000000")).containsExactlyInAnyOrder(f.a(), f.c());

        assertThat(ids(q + "&color=BLUE")).containsExactly(f.b());
        assertThat(ids(q + "&color=RED")).containsExactlyInAnyOrder(f.a(), f.c());
        assertThat(ids(q + "&color=IVORY")).containsExactly(f.c());
        assertThat(ids(q + "&pileMaterial=SILK")).containsExactly(f.b());
        assertThat(ids(q + "&condition=GOOD")).containsExactly(f.b());
        assertThat(ids(q + "&condition=MINT,EXCELLENT")).containsExactlyInAnyOrder(f.a(), f.c());

        assertThat(ids(q + "&areaMin=5&areaMax=8")).containsExactly(f.a());   // 2 m x 3 m = 6 m2
        assertThat(ids(q + "&areaMin=10")).containsExactly(f.c());            // 12 m2
        assertThat(ids(q + "&widthMax=150")).containsExactly(f.b());
        assertThat(ids(q + "&lengthMin=350")).containsExactly(f.c());

        assertThat(ids(q + "&currency=IRR&sort=PRICE_ASC")).containsExactly(f.a(), f.c());
        assertThat(ids(q + "&currency=IRR&sort=PRICE_DESC")).containsExactly(f.c(), f.a());
        assertThat(ids(q + "&sort=AREA_DESC")).containsExactly(f.c(), f.a(), f.b());
    }

    @Test
    void invalidSearchesAreRejected() {
        assertThat(call(HttpMethod.GET, SEARCH + "priceMin=100", null, null).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        var noCurrency = call(HttpMethod.GET, SEARCH + "sort=PRICE_ASC", null, null);
        assertThat(noCurrency.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(noCurrency.getBody()).containsEntry("code", "INVALID_SEARCH");
        assertThat(call(HttpMethod.GET, SEARCH + "currency=IRR&priceMin=9&priceMax=1", null, null).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(call(HttpMethod.GET, SEARCH + "q=" + "x".repeat(101), null, null).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(call(HttpMethod.GET, SEARCH + "sort=NOPE", null, null).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void paginationAndFacets() {
        Fixture f = fixture();
        String q = "q=" + f.tag();
        Map<String, Object> first = search(q + "&size=2&page=0");
        assertThat(items(first)).hasSize(2);
        assertThat(((Number) first.get("total")).longValue()).isEqualTo(3L);
        assertThat(items(search(q + "&size=2&page=1"))).hasSize(1);
        assertThat(((Number) search(q + "&size=500").get("size")).intValue()).isEqualTo(50);

        @SuppressWarnings("unchecked")
        Map<String, Map<String, Number>> facets = (Map<String, Map<String, Number>>) search(q + "&facets=true").get("facets");
        assertThat(facets.get("REGION")).containsOnlyKeys("ISFAHAN", "TABRIZ", "KASHAN");
        assertThat(facets.get("CURRENCY").get("IRR").longValue()).isEqualTo(2L);
        assertThat(facets.get("CURRENCY").get("USD").longValue()).isEqualTo(1L);
        assertThat(facets.get("CARPET_TYPE").get("NEW_HANDMADE").longValue()).isEqualTo(3L);
    }

    @Test
    void resultsCarryEverythingACardNeeds() {
        Fixture f = fixture();
        Map<String, Object> hit = items(search("q=" + f.tag() + "&region=ISFAHAN")).get(0);
        assertThat(hit).containsEntry("currency", "IRR").containsEntry("regionCode", "ISFAHAN")
                .containsEntry("availability", "AVAILABLE").containsEntry("sellerVerification", "UNVERIFIED");
        assertThat((String) hit.get("thumbUrl")).isNotBlank();
        assertThat((String) hit.get("sellerName")).isEqualTo("Test Gallery");
    }

    // ---------------------------------------------------------------- text search

    @Test
    void persianAndEnglishTextSearchAreNormalized() {
        String tag = "txt" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        Seller seller = newSeller();
        String arabicVariants = "\u0642\u0627\u0644\u064A \u0643\u0627\u0634\u0627\u0646";   // uses Arabic yeh and kaf
        String persianForms = "\u0642\u0627\u0644\u06CC \u06A9\u0627\u0634\u0627\u0646";    // proper Persian letters
        String id = publishListing(seller, body(tag, arabicVariants, "ISFAHAN", "WOOL", 1000000, "IRR", 200, 300,
                "MINT", List.of("RED"), List.of()));

        assertThat(ids("q=" + persianForms + " " + tag)).containsExactly(id);
        assertThat(ids("q=" + arabicVariants + " " + tag)).containsExactly(id);
        assertThat(ids("q=" + tag)).containsExactly(id);

        // coded values are searchable by their Persian and English names
        assertThat(ids("q=\u0627\u0635\u0641\u0647\u0627\u0646 " + tag)).containsExactly(id);   // اصفهان
        assertThat(ids("q=Isfahan " + tag)).containsExactly(id);
        assertThat(ids("q=isfah " + tag)).containsExactly(id);                                   // prefix
        assertThat(ids("q=tabriz " + tag)).isEmpty();
        assertThat(ids("q=" + persianForms + " nomatchword " + tag)).isEmpty();   // every word must match
    }

    @Test
    void smallTyposStillFindResults() {
        String tag = "typ" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String id = publishListing(newSeller(), body(tag, "Carpet", "ISFAHAN", "WOOL", 1000000, "IRR", 200, 300,
                "MINT", List.of("RED"), List.of()));
        assertThat(ids("q=isfahn&size=50")).contains(id);
    }

    // ---------------------------------------------------------------- read model stays in step with the domain

    @Test
    void sellerVerificationAndExpertVerificationAreSearchable() {
        Fixture f = fixture();
        String q = "q=" + f.tag();
        String admin = adminToken();
        var verified = call(HttpMethod.PUT, "/api/v1/admin/seller-organizations/" + f.s1().orgId() + "/verification",
                map("level", "BASIC_VERIFIED"), admin);
        assertThat(verified.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(ids(q + "&sellerVerification=BASIC_VERIFIED")).containsExactlyInAnyOrder(f.a(), f.c());
        assertThat(ids(q + "&sellerVerification=UNVERIFIED")).containsExactly(f.b());

        assertThat(ids(q + "&expertVerified=DIMENSIONS")).isEmpty();
        var byExpert = call(HttpMethod.PUT, "/api/v1/carpet-listings/" + f.a() + "/claims/DIMENSIONS/verification",
                map("status", "EXPERT_VERIFIED"), expertToken());
        assertThat(byExpert.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(ids(q + "&expertVerified=DIMENSIONS")).containsExactly(f.a());
        assertThat(ids(q + "&documentVerified=DIMENSIONS")).containsExactly(f.a()); // expert implies at least document
        assertThat(ids(q + "&expertVerified=REGION")).isEmpty();
    }

    @Test
    void availabilityPriceAndPublicationChangesReachSearchImmediately() {
        Fixture f = fixture();
        String q = "q=" + f.tag();

        Buyer buyer = newBuyer();
        String reservationId = (String) reserve(buyer, f.a(), 1).getBody().get("id");
        assertThat(ids(q)).containsExactlyInAnyOrder(f.b(), f.c());
        List<Map<String, Object>> all = items(search(q + "&availableOnly=false"));
        assertThat(all).hasSize(3);
        assertThat(all).anySatisfy(h -> assertThat(h).containsEntry("listingId", f.a())
                .containsEntry("availability", "RESERVED"));
        call(HttpMethod.DELETE, "/api/v1/reservations/" + reservationId, null, buyer.token());
        assertThat(ids(q)).containsExactlyInAnyOrder(f.a(), f.b(), f.c());

        var price = call(HttpMethod.PATCH, "/api/v1/carpet-listings/" + f.c() + "/price",
                map("amount", 1500000, "currency", "IRR"), f.s1().token());
        assertThat(price.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(ids(q + "&currency=IRR&priceMax=1600000")).containsExactlyInAnyOrder(f.a(), f.c());
        assertThat(ids(q + "&currency=IRR&priceMin=2000000")).isEmpty();

        assertThat(action(f.s1().token(), f.a(), "unpublish").getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(ids(q)).containsExactlyInAnyOrder(f.b(), f.c());
    }

//    @Test
//    void featuredRelatedAndRecentlyViewed() {
//        Fixture f = fixture();
//        String admin = adminToken();
//        assertThat(call(HttpMethod.PUT, "/api/v1/admin/marketplace/featured/" + f.a(), map("position", 5), admin)
//                .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
//        assertThat(call(HttpMethod.PUT, "/api/v1/admin/marketplace/featured/" + f.b(), map("position", 1), admin)
//                .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
//        @SuppressWarnings("unchecked")
//        List<Map<String, Object>> featured = (List<Map<String, Object>>) (List<?>)
//                callList("/api/v1/marketplace/featured", null).getBody();
//        List<String> featuredIds = featured.stream().map(m -> (String) m.get("listingId")).toList();
//        assertThat(featuredIds).contains(f.a(), f.b());
//        assertThat(featuredIds.indexOf(f.b())).isLessThan(featuredIds.indexOf(f.a()));
//        assertThat(call(HttpMethod.DELETE, "/api/v1/admin/marketplace/featured/" + f.a(), null, admin)
//                .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
//        assertThat(callList("/api/v1/marketplace/featured", null).getBody())
//                .noneMatch(m -> f.a().equals(m.get("listingId")));
//        var draft = call(HttpMethod.PUT, "/api/v1/admin/marketplace/featured/" + createDraft(f.s1()),
//                map("position", 0), admin);
//        assertThat(draft.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
//        assertThat(call(HttpMethod.PUT, "/api/v1/admin/marketplace/featured/" + f.c(), map("position", 0),
//                f.s1().token()).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
//
//        var related = callList("/api/v1/marketplace/listings/" + f.a() + "/related", null);
//        assertThat(related.getStatusCode()).isEqualTo(HttpStatus.OK);
//        assertThat(related.getBody()).isNotEmpty().hasSizeLessThanOrEqualTo(8)
//                .noneMatch(m -> f.a().equals(m.get("listingId")))
//                .allMatch(m -> "AVAILABLE".equals(m.get("availability")));
//
//        Buyer buyer = newBuyer();
//        assertThat(callList("/api/v1/marketplace/recently-viewed", null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
//        assertThat(call(HttpMethod.POST, "/api/v1/marketplace/recently-viewed/" + f.a(), null, buyer.token())
//                .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
//        assertThat(call(HttpMethod.POST, "/api/v1/marketplace/recently-viewed/" + f.b(), null, buyer.token())
//                .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
//        assertThat(call(HttpMethod.POST, "/api/v1/marketplace/recently-viewed/" + f.a(), null, buyer.token())
//                .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT); // viewing again moves it to the front
//        List<String> recent = callList("/api/v1/marketplace/recently-viewed", buyer.token()).getBody().stream()
//                .map(m -> (String) m.get("listingId")).toList();
//        assertThat(recent).containsExactly(f.a(), f.b());
//        assertThat(call(HttpMethod.POST, "/api/v1/marketplace/recently-viewed/" + createDraft(f.s1()), null,
//                buyer.token()).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
//    }

    @Test
    void adminCanRebuildTheIndexFromTheSourceTables() {
        Fixture f = fixture();
        String q = "q=" + f.tag();
        jdbc.update("delete from listing_search where listing_id = ?", UUID.fromString(f.a()));
        assertThat(ids(q)).containsExactlyInAnyOrder(f.b(), f.c());

        assertThat(call(HttpMethod.POST, "/api/v1/admin/marketplace/reindex", null, f.s1().token()).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        var res = call(HttpMethod.POST, "/api/v1/admin/marketplace/reindex", null, adminToken());
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Number) res.getBody().get("reindexed")).intValue()).isGreaterThanOrEqualTo(3);
        assertThat(ids(q)).containsExactlyInAnyOrder(f.a(), f.b(), f.c());
    }
}
