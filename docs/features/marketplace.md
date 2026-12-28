# Marketplace: inventory and search (Phase 3, part B)

## Inventory
- Models: UNIQUE (quantity 0 or 1; the default for handmade carpets), STOCKED (quantity), MADE_TO_ORDER (lead time, not limited by stock).
- Availability is separate from moderation status: AVAILABLE, RESERVED, SOLD, UNAVAILABLE. A listing created by approval gets one unique item automatically.
- Reservations: `POST /carpet-listings/{id}/reservations` (idempotent per buyer and listing, at most 5 active per buyer, expire after 15 minutes). Orders (Phase 4) will confirm them through `InventoryApi`.
- Seller endpoints: `GET|PUT /carpet-listings/{id}/inventory`, `GET .../inventory/movements`. Public: `GET /carpet-listings/{id}/availability`.
- See ADR 0012 for the concurrency design.

## Search (`GET /api/v1/marketplace/search`)
Text `q` (Persian and English, prefix and typo tolerant), filters: `region`, `city`, `design`, `carpetType`, `condition`, `pileMaterial`, `color`, `currency` + `priceMin/priceMax`, `areaMin/areaMax`, `widthMin/widthMax`, `lengthMin/lengthMax`, `yearFrom/yearTo`, `sellerVerification`, `expertVerified`, `documentVerified`, `availableOnly` (default true). Sorting: `NEWEST`, `PRICE_ASC`, `PRICE_DESC`, `AREA_DESC`, `RELEVANCE`. `facets=true` adds counts. Page size is capped at 50.
Prices are never compared across currencies: price filters and price sorting require `currency`.
Also: `GET /marketplace/featured`, `GET /marketplace/listings/{id}/related`, `GET|POST /marketplace/recently-viewed` (authenticated, kept in Redis).
Admin: `PUT|DELETE /admin/marketplace/featured/{listingId}`, `POST /admin/marketplace/reindex`.
See ADR 0013.

## Not included yet
Favorites, inquiries and seller contact requests (Phase 4 with the buyer features); the older `GET /carpet-listings` list remains as a simple chronological list.
