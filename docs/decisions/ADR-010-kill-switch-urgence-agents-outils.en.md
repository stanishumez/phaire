# ADR-010: Emergency kill switch — suspend all agents and disable all tools

> English translation. The original, in French, is [ADR-010-kill-switch-urgence-agents-outils.md](ADR-010-kill-switch-urgence-agents-outils.md).

## Status
Accepted

## Date
2026-06-07

## Context

In production, a security incident (compromised agent, faulty OPA policy, malicious tool call) may
require stopping every active agent and MCP tool at once. The operator must be able to trigger this
stop within seconds from the console, without suspending agents one by one.

Requirements:
- a single atomic action from the React console
- double confirmation in the UI to avoid accidental triggers
- JWT required (an action by a logged-in operator, never anonymous)
- reactivation deliberately manual — no automatic "undo"
- immediate feedback: number of suspended agents + disabled tools

## Decision

**Backend**: a transactional `KillSwitchUseCase` — `agentRepository.findAll()` → filter
`APPROVED | PRODUCTION` → `agent.suspend()` + `agentRepository.save()`; `toolRepository.findAll()`
→ filter `isEnabled()` → `tool.disable()` + `toolRepository.save()`. Returns
`{suspendedAgents, disabledTools}`.

**Endpoint**: `POST /api/admin/kill-switch`, protected by the standard JWT filter chain
(`@Order(3)`). No dedicated route in the security configuration — the `hasRole("OPERATOR")`
convention is enough.

**Frontend**: a `/kill-switch` route with a danger affordance (red), in two steps: primary button →
confirmation → API call. After success, it shows the counters and guidance for manual reactivation.

**Navigation**: a red "Kill Switch" entry in the sidebar (`text-red-500/70`, `hover:text-red-400`)
to set it apart from the operational entries.

## Alternatives Considered

### NetworkPolicy "nuke" (cut the agents' network)
- Pro: a more radical stop (also cuts connections in progress)
- Con: requires kubectl / k8s access outside the console; out of reach for a non-infrastructure
  operator
- Rejected: the console must be enough for the on-call operator

### Unauthenticated endpoint behind an internal NetworkPolicy
- Pro: reachable even if the JWT is compromised
- Con: extra attack surface; NetworkPolicy does not cover this case today
- Rejected: Phase 2 scope if the need arises

### Undo / bulk reactivation
- Pro: quick recovery after a false alarm
- Con: risk of automatically reactivating agents that really are compromised; the operator must
  check each agent before putting it back into production
- Rejected: manual reactivation is mandatory (agent by agent, from the /agents and /tools pages)

## Consequences

- `POST /api/admin/kill-switch` is idempotent: triggering it again has no effect if every agent is
  already suspended.
- `PROPOSED`, `SUSPENDED` and `ARCHIVED` agents are not touched.
- Tools that are already disabled are not touched.
- Reactivation is manual, from `/agents` (Approve/Promote button) and `/tools` (Enable toggle).
- A `WARN` log with the counters is emitted on every activation, for the audit trail.
