# ADR 0009: Per-attribute claim verification
Status: accepted
Every important carpet attribute (region, design, materials, knot density, dimensions, age, natural dyes, handmade, condition, provenance, authenticity) has a claim with one of: UNVERIFIED (no row), SELLER_DECLARED, DOCUMENT_VERIFIED, EXPERT_VERIFIED.
Rules, enforced in the CarpetListing aggregate (and covered by unit and API tests):
- Sellers only ever produce SELLER_DECLARED. A new or changed value always resets that claim, discarding earlier verification and evidence.
- DOCUMENT_VERIFIED needs an administrator and a supporting document linked to that claim.
- EXPERT_VERIFIED needs the EXPERT role; administrators cannot set it. Members of the listing's own organization cannot verify its claims.
- Verification happens only while a listing is SUBMITTED or APPROVED; sellers edit only DRAFT or REJECTED listings (price changes excepted).
Database: verified statuses require verified_by_user_id (CHECK). Trade-off: Phase 6 will restrict expert verification to experts assigned through an appraisal request.
