package com.mahra.carpet;

import static org.assertj.core.api.Assertions.assertThat;

import com.mahra.support.CatalogTestSupport;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

class CarpetListingIntegrationTest extends CatalogTestSupport {

    @SuppressWarnings("unchecked")
    private static Map<String, Object> mutable(Map<String, Object> body) {
        Map<String, Object> copy = new java.util.LinkedHashMap<>(body);
        copy.put("specification", new java.util.LinkedHashMap<>((Map<String, Object>) body.get("specification")));
        return copy;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> spec(Map<String, Object> body) {
        return (Map<String, Object>) body.get("specification");
    }

    // ---------------------------------------------------------------- reference data

    @Test
    void referenceDataIsPublicAndBilingual() {
        var res = callList("/api/v1/reference/regions", null);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(res.getBody()).anySatisfy(v -> {
            assertThat(v).containsEntry("code", "ISFAHAN");
            assertThat((String) v.get("nameFa")).isNotBlank();
            assertThat(v).containsEntry("nameEn", "Isfahan");
        });
        assertThat(callList("/api/v1/reference/carpet-types", null).getBody()).hasSize(7);
        assertThat(call(HttpMethod.GET, "/api/v1/reference/unknown", null, null).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ---------------------------------------------------------------- creation, validation

    @Test
    void draftStartsWithSellerDeclaredClaimsOnly() {
        Seller seller = newSeller();
        var res = createListing(seller, completeListingBody());
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(res.getBody()).containsEntry("status", "DRAFT");
        assertThat(claimStatus(res.getBody(), "REGION")).isEqualTo("SELLER_DECLARED");
        assertThat(claimStatus(res.getBody(), "DIMENSIONS")).isEqualTo("SELLER_DECLARED");
        assertThat(claimStatus(res.getBody(), "PROVENANCE")).isEqualTo("UNVERIFIED");
        assertThat(claimStatus(res.getBody(), "AUTHENTICITY")).isEqualTo("UNVERIFIED");
    }

    @Test
    void unknownReferenceCodesAreRejected() {
        Seller seller = newSeller();
        Map<String, Object> body = mutable(completeListingBody());
        spec(body).put("regionCode", "ATLANTIS");
        var res = createListing(seller, body);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(res.getBody()).containsEntry("code", "INVALID_REFERENCE");

        Map<String, Object> colors = mutable(completeListingBody());
        colors.put("dominantColors", List.of("PLAID"));
        assertThat(createListing(seller, colors).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void pricesFollowThePrecisionOfTheirCurrency() {
        Seller seller = newSeller();
        Map<String, Object> irrDecimals = mutable(completeListingBody());
        irrDecimals.put("priceAmount", 1250000.5);
        var r1 = createListing(seller, irrDecimals);
        assertThat(r1.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(r1.getBody()).containsEntry("code", "INVALID_PRICE_PRECISION");

        Map<String, Object> usd = mutable(completeListingBody());
        usd.put("currency", "USD");
        usd.put("priceAmount", 4500.5);
        assertThat(createListing(seller, usd).getStatusCode()).isEqualTo(HttpStatus.CREATED);

        usd.put("priceAmount", 4500.999);
        assertThat(createListing(seller, usd).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        Map<String, Object> eur = mutable(completeListingBody());
        eur.put("currency", "EUR");
        var r2 = createListing(seller, eur);
        assertThat(r2.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(r2.getBody()).containsEntry("code", "UNSUPPORTED_CURRENCY");

        Map<String, Object> orphanCurrency = mutable(completeListingBody());
        orphanCurrency.remove("priceAmount");
        assertThat(createListing(seller, orphanCurrency).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void beanValidationRejectsOutOfRangeSpecifications() {
        Seller seller = newSeller();
        Map<String, Object> body = mutable(completeListingBody());
        spec(body).put("knotDensityRaj", 900);
        spec(body).put("naturalDyePercent", 150);
        var res = createListing(seller, body);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(res.getBody()).containsEntry("code", "VALIDATION_ERROR").containsKey("errors");
    }

    // ---------------------------------------------------------------- authorization

    @Test
    void strangersCannotCreateInOrSeeAnotherSellersDrafts() {
        Seller owner = newSeller();
        Seller stranger = newSeller();
        String id = createDraft(owner);

        assertThat(createListing(new Seller(stranger.token(), owner.orgId(), stranger.email()), minimalListingBody())
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.GET, "/api/v1/carpet-listings/" + id, null, stranger.token()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.GET, "/api/v1/carpet-listings/" + id, null, null).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.PUT, "/api/v1/carpet-listings/" + id, completeListingBody(), stranger.token())
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(action(stranger.token(), id, "submit").getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.GET, "/api/v1/carpet-listings/" + id, null, owner.token()).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void staffPermissionsDecideWhoMayManageTheCatalog() {
        Seller owner = newSeller();
        String handlerEmail = uniqueEmail();
        accessToken(handlerEmail);
        String editorEmail = uniqueEmail();
        accessToken(editorEmail);
        call(HttpMethod.POST, "/api/v1/seller-organizations/" + owner.orgId() + "/staff",
                map("email", handlerEmail, "role", "ORDER_HANDLER"), owner.token());
        call(HttpMethod.POST, "/api/v1/seller-organizations/" + owner.orgId() + "/staff",
                map("email", editorEmail, "role", "CATALOG_EDITOR"), owner.token());
        String handlerToken = (String) login(handlerEmail, PASSWORD).get("accessToken");
        String editorToken = (String) login(editorEmail, PASSWORD).get("accessToken");

        assertThat(createListing(new Seller(handlerToken, owner.orgId(), handlerEmail), minimalListingBody())
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(createListing(new Seller(editorToken, owner.orgId(), editorEmail), minimalListingBody())
                .getStatusCode()).isEqualTo(HttpStatus.CREATED);

        // read-only staff can still see the organization's listings
        var list = call(HttpMethod.GET, "/api/v1/seller-organizations/" + owner.orgId() + "/carpet-listings", null,
                handlerToken);
        assertThat(list.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<?>) list.getBody().get("items")).isNotEmpty();
    }

    @Test
    void onlyAdminsCanModerate() {
        Seller seller = newSeller();
        String id = createSubmittableListing(seller);
        action(seller.token(), id, "submit");
        assertThat(call(HttpMethod.POST, "/api/v1/admin/carpet-listings/" + id + "/approve", null, seller.token())
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.GET, "/api/v1/admin/carpet-listings", null, seller.token()).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    // ---------------------------------------------------------------- lifecycle and moderation

    @Test
    void incompleteListingCannotBeSubmitted() {
        Seller seller = newSeller();
        String id = (String) createListing(seller, minimalListingBody()).getBody().get("id");
        var res = action(seller.token(), id, "submit");
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(res.getBody()).containsEntry("code", "LISTING_INCOMPLETE");
        assertThat((String) res.getBody().get("detail")).contains("price").contains("image");
    }

    @Test
    void approvalPublishesAListingWithoutLeakingPrivateData() {
        Seller seller = newSeller();
        String id = createSubmittableListing(seller);
        var submitted = action(seller.token(), id, "submit");
        assertThat(submitted.getBody()).containsEntry("status", "SUBMITTED");
        assertThat(call(HttpMethod.GET, "/api/v1/carpet-listings/" + id, null, null).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        String admin = adminToken();
        var queue = call(HttpMethod.GET, "/api/v1/admin/carpet-listings?status=SUBMITTED&size=50", null, admin);
        assertThat(queue.getStatusCode()).isEqualTo(HttpStatus.OK);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> queued = (List<Map<String, Object>>) queue.getBody().get("items");
        assertThat(queued).anyMatch(l -> id.equals(l.get("id")));

        assertThat(call(HttpMethod.POST, "/api/v1/admin/carpet-listings/" + id + "/approve", null, admin)
                .getStatusCode()).isEqualTo(HttpStatus.OK);

        var publicView = call(HttpMethod.GET, "/api/v1/carpet-listings/" + id, null, null);
        assertThat(publicView.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(publicView.getBody()).containsEntry("status", "APPROVED")
                .doesNotContainKey("createdByUserId").containsEntry("rejectionReason", null);
        assertThat(mediaOf(publicView.getBody())).isNotEmpty().allSatisfy(m -> {
            @SuppressWarnings("unchecked")
            Map<String, Object> urls = (Map<String, Object>) m.get("urls");
            assertThat(urls.get("thumb")).isNotNull();
            assertThat(urls.get("download")).isNull(); // original files can carry location metadata
        });

        var page = call(HttpMethod.GET, "/api/v1/carpet-listings?size=50", null, null);
        assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) page.getBody().get("items");
        assertThat(items).anyMatch(l -> id.equals(l.get("id")) && l.get("thumbUrl") != null);
    }

    @Test
    void rejectedListingsCanBeFixedAndResubmitted() {
        Seller seller = newSeller();
        String id = createSubmittableListing(seller);
        action(seller.token(), id, "submit");
        String admin = adminToken();
        var noReason = call(HttpMethod.POST, "/api/v1/admin/carpet-listings/" + id + "/reject", map("reason", ""), admin);
        assertThat(noReason.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        var rejected = call(HttpMethod.POST, "/api/v1/admin/carpet-listings/" + id + "/reject",
                map("reason", "Photos are too dark"), admin);
        assertThat(rejected.getBody()).containsEntry("status", "REJECTED");

        var sellerView = call(HttpMethod.GET, "/api/v1/carpet-listings/" + id, null, seller.token());
        assertThat(sellerView.getBody()).containsEntry("rejectionReason", "Photos are too dark");

        Map<String, Object> fixed = mutable(completeListingBody());
        fixed.put("title", "Isfahan medallion carpet, better photos");
        assertThat(call(HttpMethod.PUT, "/api/v1/carpet-listings/" + id, fixed, seller.token()).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(action(seller.token(), id, "submit").getBody()).containsEntry("status", "SUBMITTED");
    }

    @Test
    void invalidTransitionsAreRejected() {
        Seller seller = newSeller();
        String draft = createDraft(seller);
        var approveDraft = call(HttpMethod.POST, "/api/v1/admin/carpet-listings/" + draft + "/approve", null, adminToken());
        assertThat(approveDraft.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(approveDraft.getBody()).containsEntry("code", "INVALID_TRANSITION");
        assertThat(action(seller.token(), draft, "unpublish").getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(action(seller.token(), draft, "withdraw").getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void liveListingsAreFrozenExceptForPriceUntilUnpublished() {
        Seller seller = newSeller();
        String id = publish(seller);
        var edit = call(HttpMethod.PUT, "/api/v1/carpet-listings/" + id, completeListingBody(), seller.token());
        assertThat(edit.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(edit.getBody()).containsEntry("code", "LISTING_NOT_EDITABLE");

        var price = call(HttpMethod.PATCH, "/api/v1/carpet-listings/" + id + "/price",
                map("amount", 3000, "currency", "USD"), seller.token());
        assertThat(price.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(price.getBody()).containsEntry("currency", "USD");

        assertThat(action(seller.token(), id, "unpublish").getBody()).containsEntry("status", "DRAFT");
        assertThat(call(HttpMethod.GET, "/api/v1/carpet-listings/" + id, null, null).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.PUT, "/api/v1/carpet-listings/" + id, completeListingBody(), seller.token())
                .getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void archivedListingsAreGoneAndFinal() {
        Seller seller = newSeller();
        String id = publish(seller);
        assertThat(action(seller.token(), id, "archive").getBody()).containsEntry("status", "ARCHIVED");
        assertThat(call(HttpMethod.GET, "/api/v1/carpet-listings/" + id, null, null).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(action(seller.token(), id, "submit").getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    // ---------------------------------------------------------------- the verification model

    @Test
    void verificationFollowsStrictRulesAndResetsWhenValuesChange() {
        Seller seller = newSeller();
        String id = createDraft(seller);
        attach(seller, id, uploadImage(seller.token()), "IMAGE");
        String docId = uploadMedia(seller.token(), "LISTING_DOCUMENT", "application/pdf", PDF);
        attach(seller, id, docId, "DOCUMENT");
        var evidence = call(HttpMethod.PUT, "/api/v1/carpet-listings/" + id + "/claims/DIMENSIONS/evidence",
                map("mediaId", docId), seller.token());
        assertThat(evidence.getStatusCode()).isEqualTo(HttpStatus.OK);
        action(seller.token(), id, "submit");

        String path = "/api/v1/carpet-listings/" + id + "/claims/";
        String admin = adminToken();
        String expert = expertToken();

        // A seller can never verify, and an administrator can not pose as an expert.
        assertThat(call(HttpMethod.PUT, path + "DIMENSIONS/verification", map("status", "DOCUMENT_VERIFIED"),
                seller.token()).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.PUT, path + "DIMENSIONS/verification", map("status", "EXPERT_VERIFIED"),
                seller.token()).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.PUT, path + "DIMENSIONS/verification", map("status", "EXPERT_VERIFIED"), admin)
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.PUT, path + "DIMENSIONS/verification", map("status", "DOCUMENT_VERIFIED"), expert)
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // Document verification needs evidence on that exact claim.
        var noEvidence = call(HttpMethod.PUT, path + "REGION/verification", map("status", "DOCUMENT_VERIFIED"), admin);
        assertThat(noEvidence.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(noEvidence.getBody()).containsEntry("code", "EVIDENCE_REQUIRED");

        var docVerified = call(HttpMethod.PUT, path + "DIMENSIONS/verification", map("status", "DOCUMENT_VERIFIED"), admin);
        assertThat(docVerified.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(claimStatus(docVerified.getBody(), "DIMENSIONS")).isEqualTo("DOCUMENT_VERIFIED");

        var expertVerified = call(HttpMethod.PUT, path + "DIMENSIONS/verification",
                map("status", "EXPERT_VERIFIED", "note", "Measured in person"), expert);
        assertThat(claimStatus(expertVerified.getBody(), "DIMENSIONS")).isEqualTo("EXPERT_VERIFIED");
        var pileVerified = call(HttpMethod.PUT, path + "PILE_MATERIAL/verification", map("status", "EXPERT_VERIFIED"), expert);
        assertThat(claimStatus(pileVerified.getBody(), "PILE_MATERIAL")).isEqualTo("EXPERT_VERIFIED");

        // An undeclared attribute cannot be verified.
        var undeclared = call(HttpMethod.PUT, path + "PROVENANCE/verification", map("status", "EXPERT_VERIFIED"), expert);
        assertThat(undeclared.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(undeclared.getBody()).containsEntry("code", "CLAIM_NOT_DECLARED");

        // Changing a verified value drops its verification; untouched attributes keep theirs.
        action(seller.token(), id, "withdraw");
        Map<String, Object> changed = mutable(completeListingBody());
        spec(changed).put("widthCm", 250);
        var updated = call(HttpMethod.PUT, "/api/v1/carpet-listings/" + id, changed, seller.token());
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(claimStatus(updated.getBody(), "DIMENSIONS")).isEqualTo("SELLER_DECLARED");
        assertThat(claimStatus(updated.getBody(), "PILE_MATERIAL")).isEqualTo("EXPERT_VERIFIED");
    }

    @Test
    void evidenceMustBeAnAttachedDocumentOfTheSameListing() {
        Seller seller = newSeller();
        String id = createDraft(seller);
        String docId = uploadMedia(seller.token(), "LISTING_DOCUMENT", "application/pdf", PDF);
        var notAttached = call(HttpMethod.PUT, "/api/v1/carpet-listings/" + id + "/claims/DIMENSIONS/evidence",
                map("mediaId", docId), seller.token());
        assertThat(notAttached.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(notAttached.getBody()).containsEntry("code", "EVIDENCE_NOT_ATTACHED");

        attach(seller, id, docId, "DOCUMENT");
        var undeclared = call(HttpMethod.PUT, "/api/v1/carpet-listings/" + id + "/claims/PROVENANCE/evidence",
                map("mediaId", docId), seller.token());
        assertThat(undeclared.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(undeclared.getBody()).containsEntry("code", "CLAIM_NOT_DECLARED");
    }

    // ---------------------------------------------------------------- media on listings

    @Test
    void firstImageBecomesPrimaryAndOrderingIsManaged() {
        Seller seller = newSeller();
        String id = createDraft(seller);
        String first = uploadImage(seller.token());
        String second = uploadImage(seller.token());
        attach(seller, id, first, "IMAGE");
        var two = attach(seller, id, second, "DETAIL");
        assertThat(mediaOf(two)).hasSize(2);
        assertThat(mediaOf(two).get(0)).containsEntry("mediaId", first).containsEntry("primary", true);
        assertThat(mediaOf(two).get(1)).containsEntry("primary", false);

        var swapped = call(HttpMethod.PUT, "/api/v1/carpet-listings/" + id + "/media/" + second + "/primary", null,
                seller.token());
        assertThat(mediaOf(swapped.getBody()).stream().filter(m -> Boolean.TRUE.equals(m.get("primary"))))
                .singleElement().satisfies(m -> assertThat(m).containsEntry("mediaId", second));

        var reordered = call(HttpMethod.PUT, "/api/v1/carpet-listings/" + id + "/media/order",
                map("mediaIds", List.of(second, first)), seller.token());
        assertThat(mediaOf(reordered.getBody()).get(0)).containsEntry("mediaId", second);
        var badOrder = call(HttpMethod.PUT, "/api/v1/carpet-listings/" + id + "/media/order",
                map("mediaIds", List.of(second)), seller.token());
        assertThat(badOrder.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

        // Removing the primary promotes the remaining image and frees the file for deletion.
        var removed = call(HttpMethod.DELETE, "/api/v1/carpet-listings/" + id + "/media/" + second, null, seller.token());
        assertThat(mediaOf(removed.getBody())).singleElement().satisfies(m ->
                assertThat(m).containsEntry("mediaId", first).containsEntry("primary", true));
        assertThat(call(HttpMethod.DELETE, "/api/v1/media/" + second, null, seller.token()).getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.DELETE, "/api/v1/media/" + first, null, seller.token()).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT); // still attached
    }

    @Test
    void mediaMustBelongToTheCallerAndMatchTheRole() {
        Seller owner = newSeller();
        Seller other = newSeller();
        String id = createDraft(owner);
        String foreign = uploadImage(other.token());
        assertThat(call(HttpMethod.POST, "/api/v1/carpet-listings/" + id + "/media",
                map("mediaId", foreign, "role", "IMAGE"), owner.token()).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        String pdf = uploadMedia(owner.token(), "LISTING_DOCUMENT", "application/pdf", PDF);
        var wrongRole = call(HttpMethod.POST, "/api/v1/carpet-listings/" + id + "/media",
                map("mediaId", pdf, "role", "IMAGE"), owner.token());
        assertThat(wrongRole.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(wrongRole.getBody()).containsEntry("code", "MEDIA_PURPOSE_MISMATCH");

        String image = uploadImage(owner.token());
        attach(owner, id, image, "IMAGE");
        var twice = call(HttpMethod.POST, "/api/v1/carpet-listings/" + id + "/media",
                map("mediaId", image, "role", "IMAGE"), owner.token());
        assertThat(twice.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void supportingDocumentsAreOnlyVisibleToTheOrganizationAndAdmins() {
        Seller seller = newSeller();
        String id = createSubmittableListing(seller);
        String docId = uploadMedia(seller.token(), "LISTING_DOCUMENT", "application/pdf", PDF);
        attach(seller, id, docId, "DOCUMENT");
        action(seller.token(), id, "submit");
        call(HttpMethod.POST, "/api/v1/admin/carpet-listings/" + id + "/approve", null, adminToken());

        var publicView = call(HttpMethod.GET, "/api/v1/carpet-listings/" + id, null, null).getBody();
        assertThat(mediaOf(publicView)).noneMatch(m -> "DOCUMENT".equals(m.get("role")));

        var sellerView = call(HttpMethod.GET, "/api/v1/carpet-listings/" + id, null, seller.token()).getBody();
        assertThat(mediaOf(sellerView)).anyMatch(m -> "DOCUMENT".equals(m.get("role")));
        var adminView = call(HttpMethod.GET, "/api/v1/carpet-listings/" + id, null, adminToken()).getBody();
        assertThat(mediaOf(adminView)).anyMatch(m -> "DOCUMENT".equals(m.get("role")));
    }

    @Test
    void organizationListingsSupportStatusFilterAndPagination() {
        Seller seller = newSeller();
        for (int i = 0; i < 3; i++) {
            createDraft(seller);
        }
        var page = call(HttpMethod.GET, "/api/v1/seller-organizations/" + seller.orgId()
                + "/carpet-listings?status=DRAFT&page=0&size=2", null, seller.token());
        assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<?>) page.getBody().get("items")).hasSize(2);
        assertThat(((Number) page.getBody().get("total")).longValue()).isEqualTo(3L);
        var oversized = call(HttpMethod.GET, "/api/v1/seller-organizations/" + seller.orgId()
                + "/carpet-listings?size=500", null, seller.token());
        assertThat(((Number) oversized.getBody().get("size")).intValue()).isEqualTo(50);
    }
}
