# API guidelines
- Base path `/api/v1`; DTO records only, never JPA entities.
- Errors: `application/problem+json` with `type`, `title`, `status`, `detail`, `instance`, `code`, `traceId`.
- Collections are paginated and bounded; sorting/filtering via query parameters.
- Critical writes accept an `Idempotency-Key` header (table `idempotency_keys`).
- Clients may send `X-Correlation-Id` (8-64 chars, `[A-Za-z0-9-]`); otherwise one is generated.
