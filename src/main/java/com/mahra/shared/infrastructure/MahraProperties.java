package com.mahra.shared.infrastructure;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Strongly typed, validated configuration. Missing required values fail startup. */
@Validated
@ConfigurationProperties(prefix = "mahra")
public record MahraProperties(boolean apiDocsPublic, @Valid @NotNull Storage storage, @Valid @NotNull Cache cache) {

    public record Storage(@NotBlank String endpoint, @NotBlank String region, @NotBlank String bucket,
                          @NotBlank String accessKey, @NotBlank String secretKey, boolean pathStyleAccess) {}

    public record Cache(@NotNull Duration defaultTtl, Map<String, Duration> policies) {
        public Cache {
            policies = policies == null ? Map.of() : Map.copyOf(policies);
        }
    }
}
