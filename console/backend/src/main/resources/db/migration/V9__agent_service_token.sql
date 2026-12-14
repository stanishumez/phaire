-- Service token for n8n workflow agents (nullable — UI-created agents don't have one)
ALTER TABLE agents ADD COLUMN service_token VARCHAR(36);
