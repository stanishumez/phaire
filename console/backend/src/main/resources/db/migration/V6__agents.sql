CREATE TABLE agents (
    id                   UUID         PRIMARY KEY,
    technical_id         VARCHAR(255) NOT NULL UNIQUE,
    name                 VARCHAR(255) NOT NULL,
    description          TEXT,
    business_owner       VARCHAR(255),
    technical_owner      VARCHAR(255),
    environment          VARCHAR(50)  NOT NULL,
    status               VARCHAR(50)  NOT NULL,
    risk_level           VARCHAR(50)  NOT NULL,
    ai_act_classification VARCHAR(50) NOT NULL,
    log_mode             VARCHAR(50)  NOT NULL,
    log_retention_days   INT          NOT NULL DEFAULT 90,
    allowed_tools        TEXT         NOT NULL DEFAULT '[]',
    allowed_models       TEXT         NOT NULL DEFAULT '[]',
    created_at           TIMESTAMPTZ  NOT NULL,
    updated_at           TIMESTAMPTZ  NOT NULL
);
