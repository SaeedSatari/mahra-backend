# Carpet catalog (Phase 3, part A)

**Listing lifecycle:** DRAFT -> SUBMITTED -> APPROVED (public) | REJECTED (with reason, editable, resubmit). APPROVED -> DRAFT (unpublish). ARCHIVED is final.
**Who can do what:** owner, MANAGER and CATALOG_EDITOR manage listings; ORDER_HANDLER can only read; administrators review and approve; strangers get 404.
**Specification:** region, city, weaving area, design, pattern, motif, pile/warp/weft material, knot type, knot density (raj and per dm2), dimensions (area computed by the database), production period, natural dye %, handmade flag, condition, damage and restoration notes, provenance, authenticity statement, dominant and secondary colors. Codes come from reference tables with Persian and English names (`GET /api/v1/reference/{category}`).
**Verification:** see ADR 0009. Public responses show each attribute's status, never seller-private data.
**Media:** see ADR 0010. Roles: IMAGE, BACKSIDE, DETAIL, CONDITION, RESTORATION (images) and DOCUMENT, EXPERT_REPORT (private documents); the first image is primary automatically; up to 30 files per listing.
**Prices:** exact decimals with a currency (ADR 0011).

## Endpoints
Seller: `POST|GET /seller-organizations/{orgId}/carpet-listings`, `PUT /carpet-listings/{id}`, `PATCH /carpet-listings/{id}/price`, `POST /carpet-listings/{id}/submit|withdraw|unpublish|archive`, media: `POST /carpet-listings/{id}/media`, `PUT .../media/order`, `PUT .../media/{mediaId}/primary`, `DELETE .../media/{mediaId}`, evidence: `PUT .../claims/{attribute}/evidence`.
Public: `GET /carpet-listings` (approved, paginated), `GET /carpet-listings/{id}`, `GET /reference/{category}`.
Admin/expert: `GET /admin/carpet-listings?status=`, `POST /admin/carpet-listings/{id}/approve|reject`, `PUT /carpet-listings/{id}/claims/{attribute}/verification`.
Media: `POST /media/uploads`, `POST /media/{id}/complete`, `GET|DELETE /media/{id}`.

## Not in part A
Search and filters, inventory and reservations (part B), videos, appraisals and restoration records (Phase 6).
