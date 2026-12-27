# Module boundaries

Dependencies point downward only. Cross-module access uses a module's published API package or domain events,
never another module's repositories or tables. Enforced by `ModularityTests` (Spring Modulith) and `ArchitectureRulesTest`.

```
Layer 4  virtualplacement · search · analytics · admin · notification
Layer 3  order · payment (+commission) · shipping · review · appraisal · restoration
Layer 2  carpet · inventory · seller · buyer · expert
Layer 1  identity · media
Layer 0  shared (technical kernel only)
```

Phase 3A adds `media` (public API: `MediaApi`, `MediaPurpose`, `MediaUrls`) and `carpet` (uses only the media and seller public APIs; publishes `ListingPublished`/`ListingUnpublished`). Seller also exposes `SellerDirectory`. Phase 2 added `identity` (public API: `Role`, `UserSummary`, `UserDirectory`) and `seller` (depends only on that API). Each business module follows `api / application / domain / infrastructure`.
