# ADR 0003: Image processing in an isolated Python worker
Status: accepted (to be confirmed by the Phase 5 spike)
Decision: Java orchestrates jobs and state; segmentation and compositing run in an internal Python service behind a documented API.
Self-hosting is preferred because hosted AI providers may be unavailable from Iran and because room photos are private data.
