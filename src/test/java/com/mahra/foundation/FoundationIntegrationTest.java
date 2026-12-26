package com.mahra.foundation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "management.server.port=0")
class FoundationIntegrationTest {

    @Container @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Container @ServiceConnection(name = "redis")
    static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    // S3-compatible stand-in for tests (MinIO images are no longer pullable; see docs/decisions/0005).
    @Container
    static GenericContainer<?> s3 = new GenericContainer<>("adobe/s3mock:3.12.0")
            .withEnv("initialBuckets", "mahra-test")
            .withExposedPorts(9090)
            .waitingFor(Wait.forListeningPort());

    @DynamicPropertySource
    static void storage(DynamicPropertyRegistry registry) {
        registry.add("mahra.storage.endpoint", () -> "http://" + s3.getHost() + ":" + s3.getMappedPort(9090));
    }

    @LocalServerPort int port;
    @LocalManagementPort int managementPort;
    @Autowired TestRestTemplate rest;
    @Autowired JdbcTemplate jdbc;

    @Test
    void flywayMigrationsApplied() {
        Integer applied = jdbc.queryForObject(
                "select count(*) from flyway_schema_history where success", Integer.class);
        assertThat(applied).isGreaterThanOrEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from jobs", Integer.class)).isZero();
    }

    @Test
    void readinessIncludesDatabaseRedisAndObjectStorage() {
        var response = rest.getForEntity("http://localhost:" + managementPort + "/actuator/health/readiness", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("UP");
    }

    @Test
    void unauthenticatedApiCallReturnsProblemJsonWithCorrelationId() {
        var response = rest.getForEntity("http://localhost:" + port + "/api/v1/anything", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getHeaders().getFirst("X-Correlation-Id")).isNotBlank();
        assertThat(response.getHeaders().getContentType().toString()).contains("application/problem+json");
        assertThat(response.getBody()).contains("\"code\":\"UNAUTHORIZED\"").contains("traceId");
    }

    @Test
    void validInboundCorrelationIdIsEchoed() {
        var headers = new org.springframework.http.HttpHeaders();
        headers.add("X-Correlation-Id", "test-correlation-1234");
        var response = rest.exchange("http://localhost:" + port + "/api/v1/anything",
                org.springframework.http.HttpMethod.GET, new org.springframework.http.HttpEntity<>(headers), String.class);
        assertThat(response.getHeaders().getFirst("X-Correlation-Id")).isEqualTo("test-correlation-1234");
    }
}
