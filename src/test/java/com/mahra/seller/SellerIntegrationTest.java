package com.mahra.seller;

import static org.assertj.core.api.Assertions.assertThat;

import com.mahra.support.AbstractIntegrationTest;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

class SellerIntegrationTest extends AbstractIntegrationTest {

    private Map<String, Object> registrationBody(String slug) {
        Map<String, Object> store = new HashMap<>();
        store.put("name", "Isfahan Carpets");
        store.put("description", "Hand-knotted rugs");
        store.put("city", "Isfahan");
        store.put("country", "ir");
        Map<String, Object> body = new HashMap<>();
        body.put("type", "GALLERY");
        body.put("legalName", "Isfahan Carpets Co.");
        body.put("displayName", "Isfahan Carpets");
        body.put("slug", slug);
        body.put("store", store);
        return body;
    }

    private static String slug() {
        return "shop-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private String login(String email) {
        return (String) login(email, PASSWORD).get("accessToken");
    }

    @Test
    void customerBecomesSellerWithStoreAndSellerRole() {
        String email = uniqueEmail();
        String token = accessToken(email);
        String slug = slug();
        var res = call(HttpMethod.POST, "/api/v1/seller-organizations", registrationBody(slug), token);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(res.getBody()).containsEntry("verificationLevel", "UNVERIFIED").containsEntry("myAccess", "OWNER");

        // The new role appears in tokens issued afterwards.
        var me = call(HttpMethod.GET, "/api/v1/users/me", null, login(email));
        assertThat((Iterable<Object>) me.getBody().get("roles")).contains("SELLER");

        // One organization per owner; slugs are unique.
        assertThat(call(HttpMethod.POST, "/api/v1/seller-organizations", registrationBody(slug()), token)
                .getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(call(HttpMethod.POST, "/api/v1/seller-organizations", registrationBody(slug),
                accessToken(uniqueEmail())).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void publicStoreHidesPrivateFields() {
        String slug = slug();
        call(HttpMethod.POST, "/api/v1/seller-organizations", registrationBody(slug), accessToken(uniqueEmail()));
        var pub = call(HttpMethod.GET, "/api/v1/stores/" + slug, null, null);
        assertThat(pub.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(pub.getBody()).containsEntry("sellerName", "Isfahan Carpets")
                .doesNotContainKeys("legalName", "contactEmail", "contactPhone", "addressLine");
        assertThat(call(HttpMethod.GET, "/api/v1/stores/does-not-exist", null, null).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void invalidSlugIsRejected() {
        var res = call(HttpMethod.POST, "/api/v1/seller-organizations", registrationBody("Bad Slug!"),
                accessToken(uniqueEmail()));
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void strangersCannotSeeOrChangeAnotherSellersOrganization() {
        String ownerToken = accessToken(uniqueEmail());
        String orgId = (String) call(HttpMethod.POST, "/api/v1/seller-organizations", registrationBody(slug()),
                ownerToken).getBody().get("id");
        String strangerToken = accessToken(uniqueEmail());

        assertThat(call(HttpMethod.GET, "/api/v1/seller-organizations/" + orgId, null, strangerToken).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.PATCH, "/api/v1/seller-organizations/" + orgId,
                Map.of("legalName", "Hijacked", "displayName", "Hijacked"), strangerToken).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.GET, "/api/v1/seller-organizations/" + orgId + "/staff", null, strangerToken)
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.GET, "/api/v1/seller-organizations/" + orgId, null, ownerToken).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void staffPermissionsFollowTheirRole() {
        String ownerToken = accessToken(uniqueEmail());
        String orgId = (String) call(HttpMethod.POST, "/api/v1/seller-organizations", registrationBody(slug()),
                ownerToken).getBody().get("id");

        String handlerEmail = uniqueEmail();
        String handlerToken = accessToken(handlerEmail);
        var added = call(HttpMethod.POST, "/api/v1/seller-organizations/" + orgId + "/staff",
                Map.of("email", handlerEmail, "role", "ORDER_HANDLER"), ownerToken);
        assertThat(added.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        // An order handler can view the organization but not change it or manage staff.
        assertThat(call(HttpMethod.GET, "/api/v1/seller-organizations/" + orgId, null, handlerToken).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(call(HttpMethod.PATCH, "/api/v1/seller-organizations/" + orgId,
                Map.of("legalName", "X Co", "displayName", "X"), handlerToken).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.GET, "/api/v1/seller-organizations/" + orgId + "/staff", null, handlerToken)
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // Duplicate staff entries are rejected; removing staff revokes the staff role.
        assertThat(call(HttpMethod.POST, "/api/v1/seller-organizations/" + orgId + "/staff",
                Map.of("email", handlerEmail, "role", "MANAGER"), ownerToken).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        String handlerId = (String) added.getBody().get("userId");
        assertThat(call(HttpMethod.DELETE, "/api/v1/seller-organizations/" + orgId + "/staff/" + handlerId, null,
                ownerToken).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.GET, "/api/v1/seller-organizations/" + orgId, null, handlerToken).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        var me = call(HttpMethod.GET, "/api/v1/users/me", null, login(handlerEmail));
        assertThat((Iterable<Object>) me.getBody().get("roles")).doesNotContain("SELLER_STAFF");
    }

    @Test
    void onlyAdminsCanChangeVerificationLevel() {
        String ownerToken = accessToken(uniqueEmail());
        String slug = slug();
        String orgId = (String) call(HttpMethod.POST, "/api/v1/seller-organizations", registrationBody(slug),
                ownerToken).getBody().get("id");

        assertThat(call(HttpMethod.PUT, "/api/v1/admin/seller-organizations/" + orgId + "/verification",
                Map.of("level", "PROFESSIONAL_VERIFIED"), ownerToken).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        String admin = (String) login("superadmin@mahra.test", "Sup3rSecret-pass1").get("accessToken");
        var ok = call(HttpMethod.PUT, "/api/v1/admin/seller-organizations/" + orgId + "/verification",
                Map.of("level", "BASIC_VERIFIED"), admin);
        assertThat(ok.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(call(HttpMethod.GET, "/api/v1/stores/" + slug, null, null).getBody())
                .containsEntry("verificationLevel", "BASIC_VERIFIED");
    }
}
