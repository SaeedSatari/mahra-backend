# ADR 0002: PostgreSQL-backed jobs and transactional outbox
Status: accepted
Decision: jobs and outbox events live in PostgreSQL (V1 migration) and are claimed with SKIP LOCKED. Redis queues rejected as source of truth.
Trade-off: lower raw throughput than a broker; gains transactional consistency, observability, no extra infrastructure. Kafka/RabbitMQ can later read the outbox.
