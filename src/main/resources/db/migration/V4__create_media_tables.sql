-- Supported currencies are data, not code: add a row to support a new one.
CREATE TABLE currencies (
    code        VARCHAR(3) PRIMARY KEY CHECK (code = upper(code)),
    minor_units SMALLINT   NOT NULL CHECK (minor_units BETWEEN 0 AND 4),
    active      BOOLEAN    NOT NULL DEFAULT TRUE
);
INSERT INTO currencies (code, minor_units) VALUES ('IRR', 0), ('USD', 2);

CREATE TABLE media_assets (
    id                UUID PRIMARY KEY,
    owner_user_id     UUID         NOT NULL REFERENCES users (id),
    purpose           VARCHAR(30)  NOT NULL CHECK (purpose IN ('LISTING_IMAGE', 'LISTING_DOCUMENT')),
    original_filename VARCHAR(200) NOT NULL,
    content_type      VARCHAR(100) NOT NULL,
    declared_size     BIGINT       NOT NULL CHECK (declared_size > 0),
    size_bytes        BIGINT,
    status            VARCHAR(20)  NOT NULL CHECK (status IN ('PENDING_UPLOAD', 'READY', 'FAILED')),
    visibility        VARCHAR(10)  NOT NULL CHECK (visibility IN ('PUBLIC', 'PRIVATE')),
    width             INT,
    height            INT,
    sha256            VARCHAR(64),
    object_prefix     VARCHAR(300) NOT NULL UNIQUE,
    attached          BOOLEAN      NOT NULL DEFAULT FALSE,
    failure_reason    VARCHAR(100),
    created_at        TIMESTAMPTZ  NOT NULL,
    updated_at        TIMESTAMPTZ  NOT NULL,
    version           BIGINT       NOT NULL DEFAULT 0
);
CREATE INDEX idx_media_owner ON media_assets (owner_user_id, created_at DESC);
CREATE INDEX idx_media_pending ON media_assets (created_at) WHERE status = 'PENDING_UPLOAD';
