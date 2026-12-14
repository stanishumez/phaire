# ADR-015: Positioning relative to agent harnesses — Phaire as the source of policy, harnesses as secondary enforcement points

> English translation. The original, in French, is [ADR-015-positionnement-harnais-agents.md](ADR-015-positionnement-harnais-agents.md).

## Status
Proposed

## Date
2026-12-14

## Context

Agent harnesses (Claude Code, LangGraph, OpenAI Agents SDK, Spring AI, n8n…) increasingly ship
native controls: permission modes, tool allowlists, hooks before and after a tool call,
enterprise-managed settings, user confirmation prompts. The MCP specification includes OAuth 2.1
authorisation, and generic MCP gateways are multiplying.

Part of Phaire overlaps with these controls: per-agent tool lists, per-call HITL, MCP relaying. If
Phaire's value rested on these functions, it would shrink with every harness release. The question:
**does Phaire merely compensate for the structural weaknesses of harnesses?**

The test: *if every harness were perfect tomorrow, which part of Phaire would still be useful?*

| Function | Survives the test | Why |
|---|---|---|
| Network boundary (NetworkPolicy, direct calls blocked) | Yes | Outside the agent's process |
| OPA decision in the gateway, fail-closed refusal | Yes | The control cannot be disabled by the agent or its operator |
| Server-side secret injection (OpenBao) | Yes | A harness runs with the agent; it cannot hide from the agent a secret it holds |
| Catalogue, lifecycle, AI Act classification | Yes | An organisational question: who is allowed to exist and act |
| Centralised policies for heterogeneous runtimes | Yes | One policy, one format, instead of N configurations |
| Audit, CSV export, DPO interface, kill switch | Yes | Evidence kept by a party other than the one executing (GDPR, AI Act art. 12 and 14) |
| Agent-side tool allowlist | No | Harnesses do it, often better |
| HITL approval experience | No | The harness knows the conversation's context |
| MCP relaying as a transport | No | A commodity being standardised |

## Decision

### 1. Mandatory enforcement stays outside the agent's process

A control running inside the harness is **never** considered a security guarantee: it is configured
by whoever it is meant to constrain and fails with them (misconfiguration, compromised agent, a
script that bypasses the harness). Phaire's guarantees stay with the gateway, OPA and the
NetworkPolicy. Harness-side controls serve early refusal and user experience.

### 2. The intellectual property is the organisation's control plane

Investment goes first to the functions that survive the test: catalogue and lifecycle, policies,
evidence and audit, secrets, network boundary. MCP relaying is treated as a commodity: if a standard
gateway one day exposes the same extension points (external decision, secret injection, traces),
adopting it is conceivable without calling the product into question.

### 3. Harnesses become secondary enforcement points (Phase 2 direction)

Policy is defined once in Phaire and propagated at two levels:

- **gateway**: mandatory enforcement, unchanged;
- **harness**: the same policy, translated into the harness's format (tool list derived from the
  catalogue, a hook that queries the OPA decision), to refuse earlier and show the user a clear
  reason.

The exact format (per-agent export endpoint, decision endpoint for hooks) will get a dedicated ADR
when a first harness is integrated. This ADR implements nothing.

### 4. Criterion for any new function

A new function is first evaluated against the perfect-harness test. If it fails, it is built only
if it is essential in the short term, and documented as such.

## Alternatives Considered

- **Competing with harnesses on their own ground** (approval inside the agent's interface, local
  permission management): rejected. A race lost in advance against harness vendors, with no
  security gain.
- **Relying only on harness controls**: rejected. No external trust boundary, policy scattered
  across runtimes, no separation between the party executing and the party keeping the evidence.
- **Formalising nothing**: rejected. The "we protect poorly equipped agents" pitch wears out with
  every harness release, and investment choices would remain implicit.

## Consequences

- Public positioning speaks of **the organisation's control plane, above any harness**, not of a
  patch for agents.
- The better harnesses get, the more enforcement points Phaire gains, instead of becoming
  redundant.
- HITL remains enforced by the gateway; an approval collected in the harness could later feed the
  same queue, without replacing the gateway-side decision.
- Future work: an ADR for integrating the first harness (policy export, decision endpoint for hooks).
