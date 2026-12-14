-- Console users (domain model)
CREATE TABLE console_users (
    id           UUID        PRIMARY KEY,
    username     VARCHAR(255) NOT NULL UNIQUE,
    display_name VARCHAR(255) NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL
);

-- Spring Security 7 WebAuthn — user entities
CREATE TABLE spring_authn_user_entities (
    id           BYTEA        PRIMARY KEY,
    name         VARCHAR(255) NOT NULL UNIQUE,
    display_name VARCHAR(255) NOT NULL
);

-- Spring Security 7 WebAuthn — credential records
CREATE TABLE spring_authn_user_credentials (
    id                        BYTEA PRIMARY KEY,
    created                   BIGINT       NOT NULL,
    last_used                 BIGINT       NOT NULL,
    label                     VARCHAR(255) NOT NULL,
    user_entity_user_id       BYTEA        NOT NULL,
    public_key                BYTEA        NOT NULL,
    signature_count           BIGINT       NOT NULL,
    uv_initialized            BOOLEAN,
    transports                TEXT,
    backup_eligible           BOOLEAN      NOT NULL,
    backup_state              BOOLEAN      NOT NULL,
    attestation_statement     BYTEA,
    attestation_client_data   BYTEA,
    attestation_auth_data     BYTEA,
    FOREIGN KEY (user_entity_user_id) REFERENCES spring_authn_user_entities (id)
);

-- Seed : admin initial (Phase 0 — passkey à enregistrer au premier login)
INSERT INTO console_users (id, username, display_name, created_at)
VALUES ('00000000-0000-0000-0000-000000000001', 'admin', 'Admin AIGateway', NOW());
