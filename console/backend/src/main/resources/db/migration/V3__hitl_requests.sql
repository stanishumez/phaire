CREATE TABLE hitl_requests (
    id                    UUID         PRIMARY KEY,
    agent_namespace       VARCHAR(255) NOT NULL,
    agent_service_account VARCHAR(255) NOT NULL,
    tool_name             VARCHAR(255) NOT NULL,
    arguments_json        TEXT         NOT NULL,
    created_at            TIMESTAMPTZ  NOT NULL,
    expires_at            TIMESTAMPTZ  NOT NULL,
    status                VARCHAR(16)  NOT NULL DEFAULT 'PENDING',
    decided_at            TIMESTAMPTZ,
    decided_by            VARCHAR(255),
    reject_reason         TEXT
);

CREATE INDEX idx_hitl_status ON hitl_requests (status);
CREATE INDEX idx_hitl_expires ON hitl_requests (expires_at) WHERE status = 'PENDING';
