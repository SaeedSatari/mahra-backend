CREATE TABLE seller_organizations (
    id                 UUID PRIMARY KEY,
    owner_user_id      UUID         NOT NULL UNIQUE REFERENCES users (id),
    type               VARCHAR(20)  NOT NULL CHECK (type IN
                       ('INDIVIDUAL', 'GALLERY', 'MANUFACTURER', 'WORKSHOP', 'MERCHANT', 'CONSIGNMENT')),
    legal_name         VARCHAR(200) NOT NULL,
    display_name       VARCHAR(120) NOT NULL,
    verification_level VARCHAR(30)  NOT NULL DEFAULT 'UNVERIFIED' CHECK (verification_level IN
                       ('UNVERIFIED', 'BASIC_VERIFIED', 'PROFESSIONAL_VERIFIED')),
    status             VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'SUSPENDED')),
    contact_email      VARCHAR(254),
    contact_phone      VARCHAR(32),
    created_at         TIMESTAMPTZ  NOT NULL,
    updated_at         TIMESTAMPTZ  NOT NULL,
    version            BIGINT       NOT NULL DEFAULT 0
);

CREATE TABLE stores (
    id              UUID PRIMARY KEY,
    organization_id UUID         NOT NULL UNIQUE REFERENCES seller_organizations (id) ON DELETE CASCADE,
    slug            VARCHAR(40)  NOT NULL UNIQUE CHECK (slug ~ '^[a-z0-9][a-z0-9-]{1,38}[a-z0-9]$'),
    name            VARCHAR(120) NOT NULL,
    description     TEXT,
    address_line    VARCHAR(250),
    city            VARCHAR(100),
    province        VARCHAR(100),
    country         VARCHAR(2)   NOT NULL,
    latitude        NUMERIC(9, 6) CHECK (latitude BETWEEN -90 AND 90),
    longitude       NUMERIC(9, 6) CHECK (longitude BETWEEN -180 AND 180),
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL,
    version         BIGINT       NOT NULL DEFAULT 0
);

CREATE TABLE staff_memberships (
    id              UUID PRIMARY KEY,
    organization_id UUID        NOT NULL REFERENCES seller_organizations (id) ON DELETE CASCADE,
    user_id         UUID        NOT NULL REFERENCES users (id),
    staff_role      VARCHAR(30) NOT NULL CHECK (staff_role IN ('MANAGER', 'CATALOG_EDITOR', 'ORDER_HANDLER')),
    created_at      TIMESTAMPTZ NOT NULL,
    version         BIGINT      NOT NULL DEFAULT 0,
    UNIQUE (organization_id, user_id)
);
CREATE INDEX idx_staff_user ON staff_memberships (user_id);
