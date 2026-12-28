-- Read model for marketplace search. Maintained synchronously from domain events (same transaction) and
-- rebuildable at any time with POST /api/v1/admin/marketplace/reindex.
CREATE TABLE listing_search (
    listing_id               UUID PRIMARY KEY REFERENCES carpet_listings (id) ON DELETE CASCADE,
    organization_id          UUID           NOT NULL,
    title                    VARCHAR(200)   NOT NULL,
    carpet_type_code         VARCHAR(40)    NOT NULL,
    region_code              VARCHAR(40),
    city                     VARCHAR(100),
    design_code              VARCHAR(40),
    pile_material            VARCHAR(40),
    condition_code           VARCHAR(40),
    width_cm                 NUMERIC(7, 1),
    length_cm                NUMERIC(7, 1),
    area_m2                  NUMERIC(10, 3),
    year_from                INT,
    year_to                  INT,
    price_amount             NUMERIC(19, 4),
    currency                 VARCHAR(3),
    seller_verification      VARCHAR(30)    NOT NULL,
    availability             VARCHAR(12)    NOT NULL,
    primary_media_id         UUID,
    published_at             TIMESTAMPTZ    NOT NULL,
    search_text              TEXT           NOT NULL,
    tsv                      TSVECTOR       NOT NULL,
    indexed_at               TIMESTAMPTZ    NOT NULL
);
CREATE INDEX idx_ls_tsv ON listing_search USING GIN (tsv);
CREATE INDEX idx_ls_trgm ON listing_search USING GIN (search_text gin_trgm_ops);
CREATE INDEX idx_ls_published ON listing_search (published_at DESC);
CREATE INDEX idx_ls_region ON listing_search (region_code);
CREATE INDEX idx_ls_design ON listing_search (design_code);
CREATE INDEX idx_ls_price ON listing_search (currency, price_amount);
CREATE INDEX idx_ls_availability ON listing_search (availability);

CREATE TABLE listing_search_color (
    listing_id UUID        NOT NULL REFERENCES listing_search (listing_id) ON DELETE CASCADE,
    color_code VARCHAR(40) NOT NULL,
    dominant   BOOLEAN     NOT NULL,
    PRIMARY KEY (listing_id, color_code)
);
CREATE INDEX idx_lsc_color ON listing_search_color (color_code);

CREATE TABLE listing_search_claim (
    listing_id UUID        NOT NULL REFERENCES listing_search (listing_id) ON DELETE CASCADE,
    attribute  VARCHAR(30) NOT NULL,
    status     VARCHAR(20) NOT NULL,
    PRIMARY KEY (listing_id, attribute)
);

CREATE TABLE featured_listings (
    listing_id     UUID PRIMARY KEY REFERENCES carpet_listings (id) ON DELETE CASCADE,
    position       INT         NOT NULL DEFAULT 0,
    featured_until TIMESTAMPTZ,
    created_by     UUID        NOT NULL REFERENCES users (id),
    created_at     TIMESTAMPTZ NOT NULL
);
