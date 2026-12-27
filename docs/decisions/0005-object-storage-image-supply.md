# ADR 0005: MinIO image supply risk
Status: accepted
Observed (2026-12-26/27): MinIO images cannot be pulled from Docker Hub (denied) or quay.io (401).
Decision: tests and local Docker Compose use `adobe/s3mock` (maintained, pullable). Production storage is any S3-compatible service configured through environment variables; the application only uses the S3 API.
Consequence: no MinIO web console locally. If a console or fuller S3 feature set is needed, evaluate Garage or SeaweedFS.
