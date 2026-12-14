-- Spring Security 7 JdbcPublicKeyCredentialUserEntityRepository and
-- JdbcUserCredentialRepository use setObject() (not setBytes()) for ID/FK columns,
-- so PostgreSQL receives them as character varying (the Bytes.toString() result).
-- Change these columns to TEXT so comparisons work without explicit casts.

DROP TABLE IF EXISTS user_credentials;
DROP TABLE IF EXISTS user_entities;

CREATE TABLE user_entities (
    id           TEXT         PRIMARY KEY,
    name         TEXT         NOT NULL UNIQUE,
    display_name TEXT         NOT NULL
);

CREATE TABLE user_credentials (
    credential_id               TEXT         PRIMARY KEY,
    user_entity_user_id         TEXT         NOT NULL REFERENCES user_entities(id),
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
