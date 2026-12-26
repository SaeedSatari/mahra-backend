package com.mahra.shared.infrastructure;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.s3.S3Client;

/** Readiness check: the configured bucket must be reachable. Reports no internals on failure. */
@Component("objectStorage")
class ObjectStorageHealthIndicator implements HealthIndicator {
    private final S3Client s3;
    private final String bucket;

    ObjectStorageHealthIndicator(S3Client s3, MahraProperties props) {
        this.s3 = s3;
        this.bucket = props.storage().bucket();
    }

    @Override
    public Health health() {
        try {
            s3.headBucket(b -> b.bucket(bucket));
            return Health.up().build();
        } catch (Exception e) {
            return Health.down().withDetail("error", e.getClass().getSimpleName()).build();
        }
    }
}
