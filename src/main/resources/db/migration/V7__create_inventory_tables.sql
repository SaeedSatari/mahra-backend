CREATE TABLE inventory_items (
    id             UUID PRIMARY KEY,
    listing_id     UUID        NOT NULL UNIQUE REFERENCES carpet_listings (id),
    model          VARCHAR(20) NOT NULL CHECK (model IN ('UNIQUE', 'STOCKED', 'MADE_TO_ORDER')),
    on_hand        INT,
    reserved       INT         NOT NULL DEFAULT 0,
    sold           INT         NOT NULL DEFAULT 0,
    lead_time_days INT CHECK (lead_time_days BETWEEN 1 AND 730),
    created_at     TIMESTAMPTZ NOT NULL,
    updated_at     TIMESTAMPTZ NOT NULL,
    version        BIGINT      NOT NULL DEFAULT 0,
    -- Second line of defence behind the row lock: the database itself refuses overselling.
    CONSTRAINT chk_inv_on_hand_required CHECK (model = 'MADE_TO_ORDER' OR on_hand IS NOT NULL),
    CONSTRAINT chk_inv_non_negative CHECK (reserved >= 0 AND sold >= 0 AND (on_hand IS NULL OR on_hand >= 0)),
    CONSTRAINT chk_inv_no_oversell CHECK (model = 'MADE_TO_ORDER' OR reserved <= on_hand),
    CONSTRAINT chk_inv_unique_single CHECK (model <> 'UNIQUE' OR on_hand <= 1),
    CONSTRAINT chk_inv_lead_time CHECK (model <> 'MADE_TO_ORDER' OR lead_time_days IS NOT NULL)
);

CREATE TABLE inventory_reservations (
    id                UUID PRIMARY KEY,
    inventory_item_id UUID         NOT NULL REFERENCES inventory_items (id),
    listing_id        UUID         NOT NULL,
    buyer_user_id     UUID         NOT NULL REFERENCES users (id),
    quantity          INT          NOT NULL CHECK (quantity > 0),
    status            VARCHAR(12)  NOT NULL CHECK (status IN ('ACTIVE', 'CONFIRMED', 'RELEASED', 'EXPIRED')),
    is_exclusive      BOOLEAN      NOT NULL,
    expires_at        TIMESTAMPTZ  NOT NULL,
    created_at        TIMESTAMPTZ  NOT NULL,
    resolved_at       TIMESTAMPTZ,
    reference         VARCHAR(100),
    version           BIGINT       NOT NULL DEFAULT 0
);
-- A one-of-a-kind carpet can have at most one live hold and can be sold at most once, whatever the application does.
CREATE UNIQUE INDEX uq_reservation_exclusive_active
    ON inventory_reservations (inventory_item_id) WHERE status = 'ACTIVE' AND is_exclusive;
CREATE UNIQUE INDEX uq_reservation_exclusive_sold
    ON inventory_reservations (inventory_item_id) WHERE status = 'CONFIRMED' AND is_exclusive;
CREATE INDEX idx_reservation_due ON inventory_reservations (expires_at) WHERE status = 'ACTIVE';
CREATE INDEX idx_reservation_buyer ON inventory_reservations (buyer_user_id, listing_id) WHERE status = 'ACTIVE';

CREATE TABLE inventory_movements (
    id                UUID PRIMARY KEY,
    inventory_item_id UUID        NOT NULL REFERENCES inventory_items (id),
    listing_id        UUID        NOT NULL,
    type              VARCHAR(20) NOT NULL CHECK (type IN ('INITIAL', 'ADJUST', 'RESERVE', 'RELEASE', 'EXPIRE', 'SALE')),
    on_hand_delta     INT         NOT NULL DEFAULT 0,
    reserved_delta    INT         NOT NULL DEFAULT 0,
    on_hand_after     INT,
    reserved_after    INT         NOT NULL,
    actor_user_id     UUID,
    reservation_id    UUID,
    reason            VARCHAR(300),
    created_at        TIMESTAMPTZ NOT NULL,
    version           BIGINT      NOT NULL DEFAULT 0
);
CREATE INDEX idx_movements_listing ON inventory_movements (listing_id, created_at DESC);

-- Audit trail: movements can be appended, never changed or removed.
CREATE FUNCTION inventory_movements_immutable() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'inventory_movements is append-only';
END;
$$ LANGUAGE plpgsql;
CREATE TRIGGER trg_inventory_movements_immutable
    BEFORE UPDATE OR DELETE ON inventory_movements
    FOR EACH ROW EXECUTE FUNCTION inventory_movements_immutable();
