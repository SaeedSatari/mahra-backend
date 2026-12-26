# ADR 0005: MinIO image supply risk
Status: open (partially mitigated)
Observed: `docker pull minio/minio:<tag>` is denied on Docker Hub (verified 2026-12-26).
Mitigation now: tests use `adobe/s3mock` (maintained, no credentials needed); compose pulls MinIO from quay.io.
Action before production: choose a maintained S3-compatible dev server (e.g. Garage or SeaweedFS) if quay.io images also disappear.
Production storage is an environment-configured S3 endpoint regardless of this choice.
