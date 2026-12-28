package com.mahra.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/** Fixtures for catalog tests: sellers, uploads and a complete listing body. */
public abstract class CatalogTestSupport extends AbstractIntegrationTest {
    protected static final String BUCKET = "mahra-test";
    protected static final byte[] PDF = "%PDF-1.4\n% test document\n".getBytes();

    @Autowired protected S3Client s3;
    @Autowired protected JdbcTemplate jdbc;

    public record Seller(String token, String orgId, String email) {}

    protected static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    protected Seller newSeller() {
        String email = uniqueEmail();
        String customerToken = accessToken(email);
        String slug = "shop-" + UUID.randomUUID().toString().substring(0, 8);
        var res = call(HttpMethod.POST, "/api/v1/seller-organizations",
                map("type", "GALLERY", "legalName", "Test Gallery Co", "displayName", "Test Gallery", "slug", slug,
                        "store", map("name", "Test Gallery", "country", "IR", "city", "Isfahan")), customerToken);
        assertThat(res.getStatusCode().value()).isEqualTo(201);
        String token = (String) login(email, PASSWORD).get("accessToken"); // token now carries the SELLER role
        return new Seller(token, (String) res.getBody().get("id"), email);
    }

    private static final java.util.Map<Integer, String> ADMIN_TOKENS = new java.util.HashMap<>();
    private static final java.util.Map<Integer, Long> ADMIN_TOKEN_TIMES = new java.util.HashMap<>();

    /**
     * Cached for 10 minutes (access tokens last 15) so the shared admin account is not hit by the login rate limit.
     * Cached per application context (identified by its server port): every context signs tokens with its own key.
     */
    protected synchronized String adminToken() {
        Long issuedAt = ADMIN_TOKEN_TIMES.get(port);
        if (issuedAt == null || System.currentTimeMillis() - issuedAt > 600_000) {
            ADMIN_TOKENS.put(port, (String) login("superadmin@mahra.test", "Sup3rSecret-pass1").get("accessToken"));
            ADMIN_TOKEN_TIMES.put(port, System.currentTimeMillis());
        }
        return ADMIN_TOKENS.get(port);
    }

    protected String expertToken() {
        String email = uniqueEmail();
        Map<String, Object> user = register(email);
        var grant = call(HttpMethod.PUT, "/api/v1/admin/users/" + user.get("id") + "/roles/EXPERT", null, adminToken());
        assertThat(grant.getStatusCode().value()).isEqualTo(200);
        return (String) login(email, PASSWORD).get("accessToken");
    }

    protected static byte[] jpeg(int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, w / 2, h);
        g.setColor(Color.BLUE);
        g.fillRect(w / 2, 0, w - w / 2, h);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ImageIO.write(img, "jpg", out);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out.toByteArray();
    }

    protected ResponseEntity<Map<String, Object>> initUpload(String token, String purpose, String contentType,
                                                              long size) {
        return call(HttpMethod.POST, "/api/v1/media/uploads",
                map("filename", "carpet.jpg", "contentType", contentType, "sizeBytes", size, "purpose", purpose), token);
    }

    /** Simulates the client's presigned PUT by writing straight to the object store. */
    protected void putObject(String mediaId, String contentType, byte[] bytes) {
        String prefix = jdbc.queryForObject("select object_prefix from media_assets where id = ?",
                String.class, UUID.fromString(mediaId));
        s3.putObject(PutObjectRequest.builder().bucket(BUCKET).key(prefix + "/original").contentType(contentType).build(),
                RequestBody.fromBytes(bytes));
    }

    protected String objectPrefix(String mediaId) {
        return jdbc.queryForObject("select object_prefix from media_assets where id = ?", String.class,
                UUID.fromString(mediaId));
    }

    protected ResponseEntity<Map<String, Object>> complete(String token, String mediaId) {
        return call(HttpMethod.POST, "/api/v1/media/" + mediaId + "/complete", null, token);
    }

    /** Full happy-path upload; returns the media id. */
    protected String uploadMedia(String token, String purpose, String contentType, byte[] bytes) {
        var init = initUpload(token, purpose, contentType, bytes.length);
        assertThat(init.getStatusCode().value()).isEqualTo(201);
        String mediaId = (String) init.getBody().get("mediaId");
        putObject(mediaId, contentType, bytes);
        var done = complete(token, mediaId);
        assertThat(done.getStatusCode().value()).as("complete: " + done.getBody()).isEqualTo(200);
        return mediaId;
    }

    protected String uploadImage(String token) {
        return uploadMedia(token, "LISTING_IMAGE", "image/jpeg", jpeg(900, 600));
    }

    protected Map<String, Object> completeListingBody() {
        return map("title", "Isfahan medallion carpet", "description", "Hand-knotted wool and silk carpet.",
                "carpetTypeCode", "NEW_HANDMADE", "priceAmount", 12500000, "currency", "IRR",
                "dominantColors", List.of("RED", "NAVY"), "secondaryColors", List.of("IVORY"),
                "specification", map("regionCode", "ISFAHAN", "city", "Isfahan", "designCode", "MEDALLION",
                        "pileMaterial", "WOOL", "warpMaterial", "COTTON", "weftMaterial", "COTTON",
                        "knotType", "PERSIAN_ASYMMETRIC", "knotDensityRaj", 60, "widthCm", 200, "lengthCm", 300,
                        "conditionCode", "MINT", "handmade", true));
    }

    protected Map<String, Object> minimalListingBody() {
        return map("title", "Draft carpet", "carpetTypeCode", "NEW_HANDMADE");
    }

    protected ResponseEntity<Map<String, Object>> createListing(Seller s, Map<String, Object> body) {
        return call(HttpMethod.POST, "/api/v1/seller-organizations/" + s.orgId() + "/carpet-listings", body, s.token());
    }

    protected String createDraft(Seller s) {
        var res = createListing(s, completeListingBody());
        assertThat(res.getStatusCode().value()).as("create: " + res.getBody()).isEqualTo(201);
        return (String) res.getBody().get("id");
    }

    /** Draft with one primary image, ready to submit. */
    protected String createSubmittableListing(Seller s) {
        String id = createDraft(s);
        attach(s, id, uploadImage(s.token()), "IMAGE");
        return id;
    }

    protected Map<String, Object> attach(Seller s, String listingId, String mediaId, String role) {
        var res = call(HttpMethod.POST, "/api/v1/carpet-listings/" + listingId + "/media",
                map("mediaId", mediaId, "role", role), s.token());
        assertThat(res.getStatusCode().value()).as("attach: " + res.getBody()).isEqualTo(201);
        return res.getBody();
    }

    protected ResponseEntity<Map<String, Object>> action(String token, String listingId, String action) {
        return call(HttpMethod.POST, "/api/v1/carpet-listings/" + listingId + "/" + action, null, token);
    }

    protected String publish(Seller s) {
        String id = createSubmittableListing(s);
        assertThat(action(s.token(), id, "submit").getStatusCode().value()).isEqualTo(200);
        var approved = call(HttpMethod.POST, "/api/v1/admin/carpet-listings/" + id + "/approve", null, adminToken());
        assertThat(approved.getStatusCode().value()).as("approve: " + approved.getBody()).isEqualTo(200);
        return id;
    }

    @SuppressWarnings("unchecked")
    protected static String claimStatus(Map<String, Object> listing, String attribute) {
        for (Map<String, Object> c : (List<Map<String, Object>>) listing.get("claims")) {
            if (attribute.equals(c.get("attribute"))) {
                return (String) c.get("status");
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    protected static List<Map<String, Object>> mediaOf(Map<String, Object> listing) {
        return (List<Map<String, Object>>) listing.get("media");
    }

    protected record Buyer(String id, String token) {}

    protected Buyer newBuyer() {
        String email = uniqueEmail();
        Map<String, Object> user = register(email);
        return new Buyer((String) user.get("id"), (String) login(email, PASSWORD).get("accessToken"));
    }

    /** Creates a listing from the given body, adds an image, submits and approves it. */
    protected String publishListing(Seller s, Map<String, Object> body) {
        var res = createListing(s, body);
        assertThat(res.getStatusCode().value()).as("create: " + res.getBody()).isEqualTo(201);
        String id = (String) res.getBody().get("id");
        attach(s, id, uploadImage(s.token()), "IMAGE");
        assertThat(action(s.token(), id, "submit").getStatusCode().value()).isEqualTo(200);
        var approved = call(HttpMethod.POST, "/api/v1/admin/carpet-listings/" + id + "/approve", null, adminToken());
        assertThat(approved.getStatusCode().value()).as("approve: " + approved.getBody()).isEqualTo(200);
        return id;
    }

    protected ResponseEntity<Map<String, Object>> reserve(Buyer b, String listingId, int quantity) {
        return call(HttpMethod.POST, "/api/v1/carpet-listings/" + listingId + "/reservations",
                map("quantity", quantity), b.token());
    }

    protected String availability(String listingId) {
        var res = call(HttpMethod.GET, "/api/v1/carpet-listings/" + listingId + "/availability", null, null);
        assertThat(res.getStatusCode().value()).isEqualTo(200);
        return (String) res.getBody().get("availability");
    }
}
