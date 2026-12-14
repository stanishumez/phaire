package phaire.mcp

import rego.v1

# ADR-012 — structured decision for tools/call, visible list for tools/list.

active_statuses := {"APPROVED", "PRODUCTION"}

legacy_allowlist := {
	"agents/demo-agent": {"text__echo", "data__query"},
}

tool_allowed(name) if {
	input.agent_id
	input.agent_status in active_statuses
	name in input.allowed_tools
}

tool_allowed(name) if {
	not input.agent_id
	key := sprintf("%v/%v", [input.namespace, input.service_account])
	name in legacy_allowlist[key]
}

default allow := false

allow if tool_allowed(input.tool)

default require_hitl := false

require_hitl if input.hitl_by_default

reasons contains sprintf("agent status '%v' is not active", [input.agent_status]) if {
	input.agent_id
	not input.agent_status in active_statuses
}

reasons contains sprintf("tool '%v' is not in the agent's allowedTools", [input.tool]) if {
	input.agent_id
	not input.tool in input.allowed_tools
}

reasons contains sprintf("tool '%v' not allowed for %v/%v", [input.tool, input.namespace, input.service_account]) if {
	not input.agent_id
	not allow
}

reasons contains "HITL required by tool registry" if input.hitl_by_default

decision := {"allow": allow, "require_hitl": require_hitl, "reasons": reasons}

visible_tools contains name if {
	some name in input.tools
	tool_allowed(name)
}
