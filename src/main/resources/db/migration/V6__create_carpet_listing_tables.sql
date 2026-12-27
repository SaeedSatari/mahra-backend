CREATE TABLE carpet_listings (
    id                     UUID PRIMARY KEY,
    seller_organization_id UUID         NOT NULL REFERENCES seller_organizations (id),
    created_by_user_id     UUID         NOT NULL REFERENCES users (id),
    title                  VARCHAR(200) NOT NULL,
    description            TEXT,
    carpet_type_code       VARCHAR(40)  NOT NULL REFERENCES ref_carpet_type (code),
    sale_type              VARCHAR(20)  NOT NULL DEFAULT 'DIRECT'
                           CHECK (sale_type IN ('DIRECT', 'CONSIGNMENT', 'CUSTOM_ORDER')),
    status                 VARCHAR(20)  NOT NULL
                           CHECK (status IN ('DRAFT', 'SUBMITTED', 'APPROVED', 'REJECTED', 'ARCHIVED')),
    rejection_reason       VARCHAR(1000),
    price_amount           NUMERIC(19, 4),
    currency               VARCHAR(3) REFERENCES currencies (code),
    region_code            VARCHAR(40) REFERENCES ref_region (code),
    city                   VARCHAR(100),
    weaving_area           VARCHAR(150),
    design_code            VARCHAR(40) REFERENCES ref_design (code),
    pattern_note           VARCHAR(200),
    motif                  VARCHAR(200),
    pile_material          VARCHAR(40) REFERENCES ref_material (code),
    warp_material          VARCHAR(40) REFERENCES ref_material (code),
    weft_material          VARCHAR(40) REFERENCES ref_material (code),
    knot_type              VARCHAR(40) REFERENCES ref_knot_type (code),
    knot_density_raj       INT CHECK (knot_density_raj BETWEEN 1 AND 200),
    knots_per_dm2          INT CHECK (knots_per_dm2 BETWEEN 1 AND 5000),
    width_cm               NUMERIC(7, 1) CHECK (width_cm > 0 AND width_cm <= 3000),
    length_cm              NUMERIC(7, 1) CHECK (length_cm > 0 AND length_cm <= 3000),
    area_m2                NUMERIC(10, 3) GENERATED ALWAYS AS (round(width_cm * length_cm / 10000.0, 3)) STORED,
    production_year_from   INT CHECK (production_year_from BETWEEN 1 AND 2200),
    production_year_to     INT CHECK (production_year_to BETWEEN 1 AND 2200),
    natural_dye_percent    INT CHECK (natural_dye_percent BETWEEN 0 AND 100),
    handmade               BOOLEAN,
    condition_code         VARCHAR(40) REFERENCES ref_condition (code),
    damage_notes           TEXT,
    restoration_notes      TEXT,
    provenance             TEXT,
    authenticity_statement TEXT,
    created_at             TIMESTAMPTZ  NOT NULL,
    updated_at             TIMESTAMPTZ  NOT NULL,
    published_at           TIMESTAMPTZ,
    version                BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT chk_listing_price_pair CHECK ((price_amount IS NULL) = (currency IS NULL)),
    CONSTRAINT chk_listing_price_positive CHECK (price_amount IS NULL OR price_amount > 0),
    CONSTRAINT chk_listing_years CHECK (production_year_from IS NULL OR production_year_to IS NULL
                                        OR production_year_from <= production_year_to)
);
CREATE INDEX idx_listing_org_status ON carpet_listings (seller_organization_id, status, created_at DESC);
CREATE INDEX idx_listing_status_published ON carpet_listings (status, published_at DESC);

CREATE TABLE carpet_listing_dominant_colors (
    listing_id UUID        NOT NULL REFERENCES carpet_listings (id) ON DELETE CASCADE,
    color_code VARCHAR(40) NOT NULL REFERENCES ref_color (code),
    PRIMARY KEY (listing_id, color_code)
);
CREATE TABLE carpet_listing_secondary_colors (
    listing_id UUID        NOT NULL REFERENCES carpet_listings (id) ON DELETE CASCADE,
    color_code VARCHAR(40) NOT NULL REFERENCES ref_color (code),
    PRIMARY KEY (listing_id, color_code)
);

-- One row per attribute the seller has declared. No row = UNVERIFIED / not provided.
CREATE TABLE listing_claims (
    id                  UUID PRIMARY KEY,
    listing_id          UUID        NOT NULL REFERENCES carpet_listings (id) ON DELETE CASCADE,
    attribute           VARCHAR(30) NOT NULL CHECK (attribute IN ('REGION', 'DESIGN', 'PILE_MATERIAL',
                        'WARP_MATERIAL', 'WEFT_MATERIAL', 'KNOT_DENSITY', 'DIMENSIONS', 'AGE', 'NATURAL_DYES',
                        'HANDMADE', 'CONDITION', 'PROVENANCE', 'AUTHENTICITY')),
    status              VARCHAR(20) NOT NULL CHECK (status IN ('SELLER_DECLARED', 'DOCUMENT_VERIFIED', 'EXPERT_VERIFIED')),
    declared_at         TIMESTAMPTZ NOT NULL,
    verified_by_user_id UUID REFERENCES users (id),
    verified_at         TIMESTAMPTZ,
    evidence_media_id   UUID REFERENCES media_assets (id),
    note                VARCHAR(500),
    version             BIGINT      NOT NULL DEFAULT 0,
    UNIQUE (listing_id, attribute),
    -- a verified status always records who verified it
    CONSTRAINT chk_claim_verifier CHECK ((status = 'SELLER_DECLARED') = (verified_by_user_id IS NULL))
);

CREATE TABLE carpet_listing_media (
    id         UUID PRIMARY KEY,
    listing_id UUID        NOT NULL REFERENCES carpet_listings (id) ON DELETE CASCADE,
    media_id   UUID        NOT NULL UNIQUE REFERENCES media_assets (id),
    role       VARCHAR(20) NOT NULL CHECK (role IN ('IMAGE', 'BACKSIDE', 'DETAIL', 'CONDITION', 'RESTORATION',
                           'DOCUMENT', 'EXPERT_REPORT')),
    position   INT         NOT NULL,
    is_primary BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL,
    version    BIGINT      NOT NULL DEFAULT 0
);
CREATE INDEX idx_listing_media_listing ON carpet_listing_media (listing_id, position);
