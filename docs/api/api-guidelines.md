# API guidelines
- Base path `/api/v1`; DTO records only, never JPA entities.
- Errors: `application/problem+json` with `type`, `title`, `status`, `detail`, `instance`, `code`, `traceId` (and `errors[]` for validation).
- Collections are paginated and bounded; sorting/filtering via query parameters.
- Critical writes accept an `Idempotency-Key` header (table `idempotency_keys`).
- Clients may send `X-Correlation-Id` (8-64 chars, `[A-Za-z0-9-]`); otherwise one is generated.
- Authentication: `Authorization: Bearer <access token>`. Refresh with `POST /api/v1/auth/refresh`.

## Phase 2 endpoints
Public: `POST /auth/register|login|refresh|logout`, `POST /auth/password-reset/request|confirm`, `GET /stores/{slug}`.
Authenticated: `GET|PATCH /users/me`, `POST /users/me/verification/request|confirm`, `GET /users/me/sessions`, `DELETE /users/me/sessions/{id}`,
`POST /seller-organizations`, `GET /seller-organizations/mine`, `GET|PATCH /seller-organizations/{id}`, `PUT /seller-organizations/{id}/store`, `GET|POST /seller-organizations/{id}/staff`, `DELETE /seller-organizations/{id}/staff/{userId}`.
Admin: `PUT /admin/users/{id}/status`, `PUT|DELETE /admin/users/{id}/roles/{role}`, `PUT /admin/seller-organizations/{id}/verification`.

## Phase 3 endpoints
Media: `POST /media/uploads`, `POST /media/{id}/complete`, `GET|DELETE /media/{id}`. Catalog: see docs/features/carpet-catalog.md. Inventory and search: see docs/features/marketplace.md.
Collections return `{items, total, page, size}`; `size` is capped at 50.
