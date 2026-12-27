# Local development

Prerequisites: JDK 21+, Maven 3.9+, Docker with Compose v2.

```bash
cp .env.example .env
docker compose up -d postgres redis s3                 # infrastructure only
SPRING_PROFILES_ACTIVE=local mvn spring-boot:run        # app from the IDE/CLI
# or everything in containers:
docker compose up --build
docker compose --profile observability up -d            # adds Prometheus + Grafana
```

| What | Where |
|---|---|
| API | http://localhost:8080 (everything except docs/health needs authentication until Phase 2) |
| Swagger UI (local only) | http://localhost:8080/swagger-ui.html |
| Readiness / liveness | http://localhost:8081/actuator/health/readiness, `/liveness` |
| Metrics | http://localhost:8081/actuator/prometheus |
| S3 mock endpoint | http://localhost:9000 |

Tests: `mvn verify` (Docker must be running; Testcontainers starts PostgreSQL, Redis and MinIO).

Production and staging profiles have no defaults: every variable in `application-deployed.yml` must be set or startup fails.

## Authentication in local development
The `local` and `test` profiles use an ephemeral signing key (tokens die on restart) and a mock code sender that prints verification and reset codes to the application log. Create the first admin by setting `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD` (the `test` profile uses `superadmin@mahra.test`).

## Media in local development
Uploads use presigned URLs. Inside Docker the app talks to storage at `http://s3:9090`, while browsers must use `STORAGE_PUBLIC_ENDPOINT` (default `http://localhost:9000`) in the signed URLs. The S3 mock does not validate signatures; real S3 does, so send exactly the headers returned by `POST /api/v1/media/uploads`.
