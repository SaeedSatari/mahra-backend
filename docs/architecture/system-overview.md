# System overview
Single deployable Spring Boot modular monolith (Java 21, Spring MVC) + one internal Python image-processing worker (Phase 5).
PostgreSQL is the source of truth; Redis for cache, rate limiting and locks only; S3-compatible storage for binaries.
Background work and event publication use PostgreSQL tables (`jobs`, `outbox_events`) claimed with `FOR UPDATE SKIP LOCKED`.
See `docs/decisions/` for the reasoning behind each choice.
