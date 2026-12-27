package com.mahra.identity;

import static org.assertj.core.api.Assertions.assertThat;

import com.mahra.identity.domain.CodePurpose;
import com.mahra.support.AbstractIntegrationTest;
import com.mahra.support.CapturingCodeSenderConfig;
import com.mahra.shared.security.ActiveSigningKey;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

@Import(CapturingCodeSenderConfig.class)
class IdentityFlowIntegrationTest extends AbstractIntegrationTest {

    @Autowired JdbcTemplate jdbc;
    @Autowired JwtEncoder jwtEncoder;
    @Autowired ActiveSigningKey signingKey;

    private String superAdminToken() {
        return (String) login("superadmin@mahra.test", "Sup3rSecret-pass1").get("accessToken");
    }

    @Test
    void registerLoginAndReadProfile() {
        String email = uniqueEmail();
        Map<String, Object> created = register(email);
        assertThat(created).containsEntry("email", email).doesNotContainKey("passwordHash");

        Map<String, Object> tokens = login(email, PASSWORD);
        var me = call(HttpMethod.GET, "/api/v1/users/me", null, (String) tokens.get("accessToken"));
        assertThat(me.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(me.getBody()).containsEntry("email", email).containsEntry("status", "ACTIVE");
        assertThat((Iterable<Object>) me.getBody().get("roles")).contains("CUSTOMER");
    }

    @Test
    void duplicateRegistrationAndWeakPasswordAreRejected() {
        String email = uniqueEmail();
        register(email);
        var dup = call(HttpMethod.POST, "/api/v1/auth/register",
                Map.of("email", email, "password", PASSWORD, "fullName", "X"), null);
        assertThat(dup.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        var weak = call(HttpMethod.POST, "/api/v1/auth/register",
                Map.of("email", uniqueEmail(), "password", "short1", "fullName", "X"), null);
        assertThat(weak.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(weak.getBody()).containsEntry("code", "WEAK_PASSWORD");
    }

    @Test
    void wrongPasswordAndUnknownUserGiveTheSameError() {
        String email = uniqueEmail();
        register(email);
        var wrong = call(HttpMethod.POST, "/api/v1/auth/login", Map.of("identifier", email, "password", "Wrong-pass-1"), null);
        var unknown = call(HttpMethod.POST, "/api/v1/auth/login",
                Map.of("identifier", uniqueEmail(), "password", "Wrong-pass-1"), null);
        assertThat(wrong.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(unknown.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(wrong.getBody().get("code")).isEqualTo(unknown.getBody().get("code"));
    }

    @Test
    void refreshRotatesAndReuseRevokesTheWholeSession() {
        String email = uniqueEmail();
        register(email);
        Map<String, Object> first = login(email, PASSWORD);
        String refresh1 = (String) first.get("refreshToken");

        var rotated = call(HttpMethod.POST, "/api/v1/auth/refresh", Map.of("refreshToken", refresh1), null);
        assertThat(rotated.getStatusCode()).isEqualTo(HttpStatus.OK);
        String refresh2 = (String) rotated.getBody().get("refreshToken");
        assertThat(refresh2).isNotEqualTo(refresh1);

        // Replaying the old token is treated as theft...
        var replay = call(HttpMethod.POST, "/api/v1/auth/refresh", Map.of("refreshToken", refresh1), null);
        assertThat(replay.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        // ...and kills the newest token of the same family too.
        var afterReplay = call(HttpMethod.POST, "/api/v1/auth/refresh", Map.of("refreshToken", refresh2), null);
        assertThat(afterReplay.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        Integer audited = jdbc.queryForObject(
                "select count(*) from audit_log where action = 'REFRESH_TOKEN_REUSE_DETECTED'", Integer.class);
        assertThat(audited).isGreaterThanOrEqualTo(1);
    }

    @Test
    void refreshTokensAreStoredOnlyAsHashes() {
        String email = uniqueEmail();
        register(email);
        String refresh = (String) login(email, PASSWORD).get("refreshToken");
        Integer plaintextMatches = jdbc.queryForObject(
                "select count(*) from refresh_tokens where token_hash = ?", Integer.class, refresh);
        assertThat(plaintextMatches).isZero();
    }

    @Test
    void logoutRevokesTheSession() {
        String email = uniqueEmail();
        register(email);
        String refresh = (String) login(email, PASSWORD).get("refreshToken");
        var out = call(HttpMethod.POST, "/api/v1/auth/logout", Map.of("refreshToken", refresh), null);
        assertThat(out.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        var again = call(HttpMethod.POST, "/api/v1/auth/refresh", Map.of("refreshToken", refresh), null);
        assertThat(again.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void suspensionBlocksLoginAndRefresh() {
        String email = uniqueEmail();
        Map<String, Object> created = register(email);
        String refresh = (String) login(email, PASSWORD).get("refreshToken");

        var suspended = call(HttpMethod.PUT, "/api/v1/admin/users/" + created.get("id") + "/status",
                Map.of("status", "SUSPENDED"), superAdminToken());
        assertThat(suspended.getStatusCode()).isEqualTo(HttpStatus.OK);

        var loginRes = call(HttpMethod.POST, "/api/v1/auth/login", Map.of("identifier", email, "password", PASSWORD), null);
        assertThat(loginRes.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        var refreshRes = call(HttpMethod.POST, "/api/v1/auth/refresh", Map.of("refreshToken", refresh), null);
        assertThat(refreshRes.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        call(HttpMethod.PUT, "/api/v1/admin/users/" + created.get("id") + "/status",
                Map.of("status", "ACTIVE"), superAdminToken());
        assertThat(call(HttpMethod.POST, "/api/v1/auth/login",
                Map.of("identifier", email, "password", PASSWORD), null).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void passwordResetWorksOnceAndEndsExistingSessions() {
        String email = uniqueEmail();
        register(email);
        String oldRefresh = (String) login(email, PASSWORD).get("refreshToken");

        var requested = call(HttpMethod.POST, "/api/v1/auth/password-reset/request", Map.of("identifier", email), null);
        assertThat(requested.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        String code = CapturingCodeSenderConfig.lastCode(email, CodePurpose.PASSWORD_RESET);
        assertThat(code).hasSize(6);

        var wrong = call(HttpMethod.POST, "/api/v1/auth/password-reset/confirm",
                Map.of("identifier", email, "code", "000000".equals(code) ? "111111" : "000000",
                        "newPassword", "Brand-new-pass-7"), null);
        assertThat(wrong.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

        var ok = call(HttpMethod.POST, "/api/v1/auth/password-reset/confirm",
                Map.of("identifier", email, "code", code, "newPassword", "Brand-new-pass-7"), null);
        assertThat(ok.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        var reuse = call(HttpMethod.POST, "/api/v1/auth/password-reset/confirm",
                Map.of("identifier", email, "code", code, "newPassword", "Another-pass-8"), null);
        assertThat(reuse.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

        assertThat(call(HttpMethod.POST, "/api/v1/auth/refresh", Map.of("refreshToken", oldRefresh), null)
                .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(call(HttpMethod.POST, "/api/v1/auth/login",
                Map.of("identifier", email, "password", PASSWORD), null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        login(email, "Brand-new-pass-7");
    }

    @Test
    void passwordResetRequestDoesNotRevealWhetherTheAccountExists() {
        var res = call(HttpMethod.POST, "/api/v1/auth/password-reset/request",
                Map.of("identifier", uniqueEmail()), null);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
    }

    @Test
    void emailVerificationFlow() {
        String email = uniqueEmail();
        register(email);
        String token = (String) login(email, PASSWORD).get("accessToken");
        // Registration already sent a code; request again to get a fresh known one.
        var req = call(HttpMethod.POST, "/api/v1/users/me/verification/request", Map.of("channel", "EMAIL"), token);
        assertThat(req.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        String code = CapturingCodeSenderConfig.lastCode(email, CodePurpose.VERIFY_EMAIL);
        var confirm = call(HttpMethod.POST, "/api/v1/users/me/verification/confirm",
                Map.of("channel", "EMAIL", "code", code), token);
        assertThat(confirm.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        var me = call(HttpMethod.GET, "/api/v1/users/me", null, token);
        assertThat(me.getBody()).containsEntry("emailVerified", true);
    }

    @Test
    void phoneNumbersAreNormalizedToE164() {
        var res = call(HttpMethod.POST, "/api/v1/auth/register",
                Map.of("phone", "0912 345 6789", "password", PASSWORD, "fullName", "Phone User"), null);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(res.getBody()).containsEntry("phone", "+989123456789");
        // Logging in with a different spelling of the same number works.
        var tokens = call(HttpMethod.POST, "/api/v1/auth/login",
                Map.of("identifier", "+98 912 345 6789", "password", PASSWORD), null);
        assertThat(tokens.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void loginIsRateLimitedPerIdentifier() {
        String email = uniqueEmail();
        register(email);
        int unauthorized = 0;
        HttpStatus last = null;
        for (int i = 0; i < 25; i++) {
            last = HttpStatus.valueOf(call(HttpMethod.POST, "/api/v1/auth/login",
                    Map.of("identifier", email, "password", "Wrong-pass-1"), null).getStatusCode().value());
            if (last == HttpStatus.UNAUTHORIZED) {
                unauthorized++;
            }
        }
        assertThat(unauthorized).isEqualTo(20); // the configured limit
        assertThat(last).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void sessionsCanBeListedAndRevoked() {
        String email = uniqueEmail();
        register(email);
        Map<String, Object> tokens = login(email, PASSWORD);
        String access = (String) tokens.get("accessToken");
        var sessions = callList("/api/v1/users/me/sessions", access);
        assertThat(sessions.getBody()).hasSize(1);
        String sessionId = (String) sessions.getBody().get(0).get("sessionId");
        var del = call(HttpMethod.DELETE, "/api/v1/users/me/sessions/" + sessionId, null, access);
        assertThat(del.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.POST, "/api/v1/auth/refresh",
                Map.of("refreshToken", tokens.get("refreshToken")), null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // ---- authorization and token validation

    @Test
    void customerCannotReachAdminEndpoints() {
        String token = accessToken(uniqueEmail());
        var res = call(HttpMethod.PUT, "/api/v1/admin/users/" + UUID.randomUUID() + "/status",
                Map.of("status", "SUSPENDED"), token);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void tamperedAndGarbageTokensAreRejected() {
        String token = accessToken(uniqueEmail());
        String tampered = token.substring(0, token.length() - 4) + (token.endsWith("AAAA") ? "BBBB" : "AAAA");
        assertThat(call(HttpMethod.GET, "/api/v1/users/me", null, tampered).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(call(HttpMethod.GET, "/api/v1/users/me", null, "not-a-jwt").getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void expiredAccessTokenIsRejected() {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("https://api.mahra.com").subject(UUID.randomUUID().toString())
                .issuedAt(now.minus(2, ChronoUnit.HOURS)).expiresAt(now.minus(1, ChronoUnit.HOURS))
                .claim("roles", java.util.List.of("CUSTOMER")).build();
        String expired = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).keyId(signingKey.kid()).build(), claims)).getTokenValue();
        assertThat(call(HttpMethod.GET, "/api/v1/users/me", null, expired).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void validationErrorsUseProblemDetailsWithFieldErrors() {
        var res = call(HttpMethod.POST, "/api/v1/auth/login", Map.of("identifier", "", "password", ""), null);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(res.getBody()).containsEntry("code", "VALIDATION_ERROR").containsKey("errors").containsKey("traceId");
    }

    @Test
    void adminCannotModifyThemselvesOrGrantAutomaticRoles() {
        String adminToken = superAdminToken();
        var me = call(HttpMethod.GET, "/api/v1/users/me", null, adminToken).getBody();
        var self = call(HttpMethod.PUT, "/api/v1/admin/users/" + me.get("id") + "/status",
                Map.of("status", "SUSPENDED"), adminToken);
        assertThat(self.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

        Map<String, Object> target = register(uniqueEmail());
        var automatic = call(HttpMethod.PUT, "/api/v1/admin/users/" + target.get("id") + "/roles/SELLER", null, adminToken);
        assertThat(automatic.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        var expert = call(HttpMethod.PUT, "/api/v1/admin/users/" + target.get("id") + "/roles/EXPERT", null, adminToken);
        assertThat(expert.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Iterable<Object>) expert.getBody().get("roles")).contains("EXPERT");
    }
}
