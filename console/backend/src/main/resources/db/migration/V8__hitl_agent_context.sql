-- Enrichit les demandes HITL avec le contexte agent résolu depuis le catalogue.
-- Nullable : les demandes soumises sans consoleUrl (legacy / dev local) n'ont pas ces champs.
ALTER TABLE hitl_requests ADD COLUMN agent_id     VARCHAR(255);
ALTER TABLE hitl_requests ADD COLUMN environment  VARCHAR(50);
ALTER TABLE hitl_requests ADD COLUMN risk_level   VARCHAR(50);
