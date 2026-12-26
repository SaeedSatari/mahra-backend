package com.mahra.support;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;

/** Shared containers (started once per JVM) and small HTTP helpers for API-level integration tests. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "management.server.port=0")
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);
    static final GenericContainer<?> S3 = new GenericContainer<>("adobe/s3mock:3.12.0")
            .withEnv("initialBuckets", "mahra-test").withExposedPorts(9090).waitingFor(Wait.forListeningPort());

    static {
        POSTGRES.start();
        REDIS.start();
        S3.start();
    }

    @DynamicPropertySource
    static void containers(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        r.add("spring.datasource.username", POSTGRES::getUsername);
        r.add("spring.datasource.password", POSTGRES::getPassword);
        r.add("spring.data.redis.host", REDIS::getHost);
        r.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        r.add("mahra.storage.endpoint", () -> "http://" + S3.getHost() + ":" + S3.getMappedPort(9090));
    }

    @LocalServerPort protected int port;
    @Autowired protected TestRestTemplate rest;

    protected static final String PASSWORD = "Correct-horse-9";

    protected String url(String path) {
        return "http://localhost:" + port + path;
    }

    @SuppressWarnings("unchecked")
    protected ResponseEntity<Map<String, Object>> call(HttpMethod method, String path, Object body, String bearer) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (bearer != null) {
            headers.setBearerAuth(bearer);
        }
        return (ResponseEntity<Map<String, Object>>) (ResponseEntity<?>)
                rest.exchange(url(path), method, new HttpEntity<>(body, headers), Map.class);
    }

    @SuppressWarnings("unchecked")
    protected ResponseEntity<List<Map<String, Object>>> callList(String path, String bearer) {
        HttpHeaders headers = new HttpHeaders();
        if (bearer != null) {
            headers.setBearerAuth(bearer);
        }
        return (ResponseEntity<List<Map<String, Object>>>) (ResponseEntity<?>)
                rest.exchange(url(path), HttpMethod.GET, new HttpEntity<>(headers), List.class);
    }

    protected static String uniqueEmail() {
        return "user-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }

    protected Map<String, Object> register(String email) {
        var res = call(HttpMethod.POST, "/api/v1/auth/register",
                Map.of("email", email, "password", PASSWORD, "fullName", "Test User"), null);
        if (res.getStatusCode().value() != 201) {
            throw new AssertionError("register failed: " + res.getStatusCode() + " " + res.getBody());
        }
        return res.getBody();
    }

    protected Map<String, Object> login(String identifier, String password) {
        var res = call(HttpMethod.POST, "/api/v1/auth/login", Map.of("identifier", identifier, "password", password), null);
        if (res.getStatusCode().value() != 200) {
            throw new AssertionError("login failed: " + res.getStatusCode() + " " + res.getBody());
        }
        return res.getBody();
    }

    protected String accessToken(String email) {
        register(email);
        return (String) login(email, PASSWORD).get("accessToken");
    }
}
