package phaire.mcp_test

import rego.v1

import data.phaire.mcp

agent := {
	"agent_id": "a-1",
	"agent_status": "PRODUCTION",
	"allowed_tools": ["text__echo", "admin__purge"],
}

test_allowed_tool_no_hitl if {
	d := mcp.decision with input as object.union(agent, {"tool": "text__echo", "hitl_by_default": false})
	d.allow
	not d.require_hitl
}

test_hitl_by_default_requires_hitl if {
	d := mcp.decision with input as object.union(agent, {"tool": "admin__purge", "hitl_by_default": true})
	d.allow
	d.require_hitl
	"HITL required by tool registry" in d.reasons
}

test_tool_not_in_allowed_tools_denied if {
	d := mcp.decision with input as object.union(agent, {"tool": "data__query"})
	not d.allow
	count(d.reasons) > 0
}

test_suspended_agent_denied if {
	d := mcp.decision with input as object.union(agent, {"tool": "text__echo", "agent_status": "SUSPENDED"})
	not d.allow
}

test_visible_tools_single_query if {
	v := mcp.visible_tools with input as object.union(agent, {"tools": ["text__echo", "data__query", "admin__purge"]})
	v == {"text__echo", "admin__purge"}
}

test_visible_tools_suspended_agent_empty if {
	v := mcp.visible_tools with input as object.union(agent, {"agent_status": "SUSPENDED", "tools": ["text__echo"]})
	count(v) == 0
}

test_legacy_path_still_works if {
	d := mcp.decision with input as {"namespace": "agents", "service_account": "demo-agent", "tool": "text__echo"}
	d.allow
}
