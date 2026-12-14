-- Drop old misnamed WebAuthn tables (no data yet)
DROP TABLE IF EXISTS spring_authn_user_credentials;
DROP TABLE IF EXISTS spring_authn_user_entities;

-- Spring Security 7 JdbcPublicKeyCredentialUserEntityRepository
CREATE TABLE user_entities (
    id           BYTEA        PRIMARY KEY,
    name         TEXT         NOT NULL UNIQUE,
    display_name TEXT         NOT NULL
);

-- Spring Security 7 JdbcUserCredentialRepository
-- Column names match exactly what the JDBC repository hardcodes in its SQL
CREATE TABLE user_credentials (
    credential_id               BYTEA        PRIMARY KEY,
    user_entity_user_id         BYTEA        NOT NULL REFERENCES user_entities(id),
    public_key                  BYTEA        NOT NULL,
    signature_count             BIGINT,
    uv_initialized              BOOLEAN,
    backup_eligible             BOOLEAN      NOT NULL,
    authenticator_transports    TEXT,
    public_key_credential_type  TEXT,
    backup_state                BOOLEAN      NOT NULL,
    attestation_object          BYTEA,
    attestation_client_data_json BYTEA,
    created                     TIMESTAMPTZ  NOT NULL,
    last_used                   TIMESTAMPTZ,
    label                       TEXT         NOT NULL
);
