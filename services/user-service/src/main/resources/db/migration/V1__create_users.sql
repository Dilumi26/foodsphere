-- V1: user-service tables (agreement docs/agreements/phase-2-accounts.md §3).
-- Never edit this file once it is merged: Flyway stores its checksum.
-- Any later change goes in a new V2__... file.

CREATE TABLE users (
    id            uuid         PRIMARY KEY,
    email         varchar(254) NOT NULL UNIQUE,
    phone         varchar(16)  UNIQUE,
    password_hash varchar(100),
    full_name     varchar(100) NOT NULL,
    role          varchar(20)  NOT NULL
        CHECK (role IN ('CUSTOMER', 'RESTAURANT_OWNER', 'DRIVER', 'ADMIN')),
    status        varchar(20)  NOT NULL
        CHECK (status IN ('ACTIVE', 'PENDING_APPROVAL', 'REJECTED', 'SUSPENDED', 'DELETED')),
    created_at    timestamptz  NOT NULL DEFAULT now(),
    updated_at    timestamptz  NOT NULL DEFAULT now(),
    deleted_at    timestamptz,
    version       bigint       NOT NULL DEFAULT 0,
    -- Agreed on #28 (point 3): phone and password may be empty only for a deleted account
    CONSTRAINT users_phone_required    CHECK (phone IS NOT NULL OR status = 'DELETED'),
    CONSTRAINT users_password_required CHECK (password_hash IS NOT NULL OR status = 'DELETED')
);

CREATE TABLE addresses (
    id           uuid         PRIMARY KEY,
    user_id      uuid         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    label        varchar(30),
    line1        varchar(200) NOT NULL,
    line2        varchar(200),
    city         varchar(80)  NOT NULL,
    latitude     numeric(9,6) NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude    numeric(9,6) NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    instructions varchar(300),
    is_default   boolean      NOT NULL DEFAULT false,
    created_at   timestamptz  NOT NULL DEFAULT now(),
    updated_at   timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX addresses_user_id_idx ON addresses (user_id);
-- At most one default address per user
CREATE UNIQUE INDEX addresses_one_default_per_user ON addresses (user_id) WHERE is_default;

CREATE TABLE driver_profiles (
    user_id        uuid        PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    vehicle_type   varchar(20) NOT NULL
        CHECK (vehicle_type IN ('MOTORBIKE', 'THREE_WHEELER', 'BICYCLE', 'CAR')),
    licence_plate  varchar(15) NOT NULL UNIQUE,
    licence_number varchar(20) NOT NULL UNIQUE,
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE applications (
    id              uuid         PRIMARY KEY,
    user_id         uuid         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type            varchar(20)  NOT NULL CHECK (type IN ('RESTAURANT_OWNER', 'DRIVER')),
    status          varchar(20)  NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    restaurant_name varchar(120),
    reason          varchar(500),
    reviewed_by     uuid,
    submitted_at    timestamptz  NOT NULL DEFAULT now(),
    reviewed_at     timestamptz,
    CONSTRAINT applications_owner_needs_name
        CHECK (type <> 'RESTAURANT_OWNER' OR restaurant_name IS NOT NULL),
    CONSTRAINT applications_rejection_needs_reason
        CHECK (status <> 'REJECTED' OR reason IS NOT NULL)
);
CREATE INDEX applications_user_id_idx ON applications (user_id);
CREATE INDEX applications_status_idx  ON applications (status);
-- At most one pending application per user
CREATE UNIQUE INDEX applications_one_pending_per_user ON applications (user_id) WHERE status = 'PENDING';

CREATE TABLE refresh_tokens (
    id         uuid        PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash char(64)    NOT NULL UNIQUE,
    family_id  uuid        NOT NULL,
    expires_at timestamptz NOT NULL,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX refresh_tokens_user_id_idx   ON refresh_tokens (user_id);
CREATE INDEX refresh_tokens_family_id_idx ON refresh_tokens (family_id);

CREATE TABLE password_reset_tokens (
    id         uuid        PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash char(64)    NOT NULL UNIQUE,
    expires_at timestamptz NOT NULL,
    used_at    timestamptz,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX password_reset_tokens_user_id_idx ON password_reset_tokens (user_id);
