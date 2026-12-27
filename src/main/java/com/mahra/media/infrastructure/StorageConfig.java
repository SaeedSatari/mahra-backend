package com.mahra.media.infrastructure;

import com.mahra.shared.infrastructure.MahraProperties;
import java.net.URI;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
class StorageConfig {
    /** Signs URLs for the host that browsers can reach (may differ from the internal endpoint in Docker). */
    @Bean(destroyMethod = "close")
    S3Presigner s3Presigner(MahraProperties props) {
        var s = props.storage();
        return S3Presigner.builder()
                .endpointOverride(URI.create(s.effectivePublicEndpoint()))
                .region(Region.of(s.region()))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(s.pathStyleAccess()).build())
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(s.accessKey(), s.secretKey())))
                .build();
    }
}
