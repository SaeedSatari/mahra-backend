# ADR 0012: Inventory concurrency and reservations
Status: accepted
Rule: every stock change happens inside a short transaction that first takes the item's row lock (SELECT ... FOR UPDATE). A waiting transaction then sees the committed state, so two buyers can never both get a unique carpet.
Backstops in PostgreSQL: CHECK constraints (reserved <= on_hand, unique carpets hold at most 1, no negatives) and partial unique indexes (one ACTIVE and one CONFIRMED exclusive reservation per item).
Reservations expire after a configurable time (default 15 min). Expiry happens lazily whenever someone reserves the same item and in a scheduled sweeper (one transaction per reservation, safe with several instances).
Every change appends a movement; the table rejects UPDATE/DELETE with a trigger. No audit-log writes inside the contended path: they need a second connection and could exhaust the pool while many transactions wait for one lock.
Trade-offs: a hot item serializes its buyers (fine for unique carpets); reserve-vs-unpublish is checked without locking the listing (a buyer could hold an item of a listing unpublished in the same instant; confirmation in Phase 4 re-checks).
