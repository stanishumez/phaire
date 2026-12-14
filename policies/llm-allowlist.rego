package phaire.llm

import rego.v1

# Models authorized on this platform (Phase 0: Gemini Flash + local Ollama)
allowed_models := {"gemini-flash", "local"}

default allow := false

allow if {
	input.model in allowed_models
}

deny_reason := sprintf("Model '%v' is not in the allowlist %v", [input.model, allowed_models]) if {
	not input.model in allowed_models
}
