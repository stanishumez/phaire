CREATE TABLE policies (
    id          VARCHAR(64)  PRIMARY KEY,
    label       VARCHAR(255) NOT NULL,
    content     TEXT         NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_by  VARCHAR(255)
);

INSERT INTO policies (id, label, content, updated_by) VALUES
('llm-allowlist', 'LLM — Allowlist modèles', 'package aigateway.llm

import rego.v1

allowed_models := {"gemini-flash", "local"}

default allow := false

allow if {
  input.model in allowed_models
}

deny_reason := sprintf("Model ''%v'' is not in the allowlist %v", [input.model, allowed_models]) if {
  not input.model in allowed_models
}', 'system'),
('mcp-allowlist', 'MCP — Allowlist outils', 'package aigateway.mcp

import rego.v1

tool_allowlist := {
  "agents/demo-agent": {"text__echo", "data__query", "admin__purge"},
}

default allow := false

allow if {
  key := sprintf("%v/%v", [input.namespace, input.service_account])
  input.tool in tool_allowlist[key]
}

deny_reason := sprintf(
  "Tool ''%v'' not allowed for %v/%v",
  [input.tool, input.namespace, input.service_account],
) if {
  not allow
}', 'system');
