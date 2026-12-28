package com.mahra.shared.infrastructure;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Strongly typed, validated configuration. Missing required values fail startup. */
@Validated
@ConfigurationProperties(prefix = "mahra")
public record MahraProperties(boolean apiDocsPublic, @Valid @NotNull Storage storage, @Valid @NotNull Cache cache,
                              @Valid @NotNull Security security, @Valid @NotNull Media media, @Valid @NotNull Inventory inventory) {

    /** publicEndpoint: host that browsers use for presigned URLs; defaults to endpoint when blank. */
    public record Storage(@NotBlank String endpoint, String publicEndpoint, @NotBlank String region,
                          @NotBlank String bucket, @NotBlank String accessKey, @NotBlank String secretKey,
                          boolean pathStyleAccess) {
        public String effectivePublicEndpoint() {
            return publicEndpoint == null || publicEndpoint.isBlank() ? endpoint : publicEndpoint;
        }
    }

    public record Inventory(@NotNull Duration reservationTtl, @NotNull Duration sweepInterval,
                            @Min(1) int sweepBatchSize, @Min(1) int maxActiveReservationsPerBuyer) {}

    public record Media(@Min(1) long maxImageBytes, @Min(1) long maxDocumentBytes, @Min(1) long maxPixels,
                        @Min(1) int maxDimension, @NotNull Duration uploadUrlTtl, @NotNull Duration downloadUrlTtl,
                        @Min(1) int maxUploadInitsPerHour) {}

    public record Cache(@NotNull Duration defaultTtl, Map<String, Duration> policies) {
        public Cache {
            policies = policies == null ? Map.of() : Map.copyOf(policies);
        }
    }

    public record Security(@Valid @NotNull Jwt jwt, @Valid @NotNull RateLimits rateLimits, Bootstrap bootstrap) {}

    /** Keys: PEM strings (private = PKCS8, public = X.509). The active key signs; all listed keys verify. */
    public record Jwt(@NotBlank String issuer, @NotNull Duration accessTokenTtl, @NotNull Duration refreshTokenTtl,
                      boolean ephemeralKeys, String activeKid, List<Key> keys) {
        public Jwt {
            keys = keys == null ? List.of() : List.copyOf(keys);
        }
    }

    public record Key(@NotBlank String kid, String privateKey, @NotBlank String publicKey) {}

    public record RateLimits(@Min(1) int loginAttempts, @Min(1) int loginAttemptsPerIp, @NotNull Duration loginWindow,
                             @Min(1) int otpRequests, @NotNull Duration otpWindow) {}

    /** Optional first super-admin created at startup when both values are present. */
    public record Bootstrap(String superAdminEmail, String superAdminPassword) {
        public boolean enabled() {
            return superAdminEmail != null && !superAdminEmail.isBlank()
                    && superAdminPassword != null && !superAdminPassword.isBlank();
        }
    }
}
