# ADR 0006: API conventions
Status: accepted
Base path /api/v1; breaking changes use /api/v2. Errors are RFC 9457 problem+json with code, traceId and optional errors[]. Every response carries X-Correlation-Id.
Management endpoints run on a separate port that must never be publicly exposed.
