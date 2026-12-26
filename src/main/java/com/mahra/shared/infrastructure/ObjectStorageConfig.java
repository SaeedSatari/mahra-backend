package com.mahra.shared.infrastructure;

import java.net.URI;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

/** S3-compatible client. Provider-specific details stay here; modules use the Media module's API (Phase 3). */
@Configuration
class ObjectStorageConfig {

    @Bean(destroyMethod = "close")
    S3Client s3Client(MahraProperties props) {
        var s = props.storage();
        return S3Client.builder()
                .endpointOverride(URI.create(s.endpoint()))
                .region(Region.of(s.region()))
                .forcePathStyle(s.pathStyleAccess())
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(s.accessKey(), s.secretKey())))
                .build();
    }
}
