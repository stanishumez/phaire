CREATE TABLE tools (
    id              UUID         PRIMARY KEY,
    name            VARCHAR(255) NOT NULL UNIQUE,
    mcp_server      VARCHAR(255) NOT NULL,
    description     TEXT,
    category        VARCHAR(50)  NOT NULL,
    risk_level      VARCHAR(50)  NOT NULL,
    requires_secret BOOLEAN      NOT NULL DEFAULT FALSE,
    hitl_by_default BOOLEAN      NOT NULL DEFAULT FALSE,
    enabled         BOOLEAN      NOT NULL DEFAULT TRUE,
    input_schema    TEXT,
    output_schema   TEXT,
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL
);
