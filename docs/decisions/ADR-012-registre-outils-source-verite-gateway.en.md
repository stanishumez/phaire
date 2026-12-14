# ADR-012: The console's tool registry as the MCP Gateway's source of truth

> English translation. The original, in French, is [ADR-012-registre-outils-source-verite-gateway.md](ADR-012-registre-outils-source-verite-gateway.md).

## Status
Proposed

## Date
2026-11-21

## Context

The console exposes a tool registry (`/api/tools`, `tools` table, Flyway V7) with an
enabled/disabled status, HITL by default, category, risk level and input schema. The kill switch
(ADR-010) disables every enabled tool. The product document (§5.3, §11.4, §11.8) states that
disabling a tool takes effect immediately, without a restart.

The MCP Gateway does not read this registry:

- its tool list (name, schema, upstream, secret injection, `hitlRequired`) comes from
  `/etc/gateway/config.json`, read once at startup (`gateway/src/config.ts`);
- `GET /api/agents/resolve/{technicalId}` returns `allowedTools` without filtering disabled tools;
- HITL is triggered by `hitlRequired` in the file, not by `hitlByDefault` or "force HITL" in the
  console, nor by OPA.

Consequences: disabling a tool, forcing HITL or triggering the kill switch on tools has **no effect**
on the gateway. The kill switch only blocks calls by suspending agents. The SDD
(`sdd-mcp-gateway-console.md` §2) also expects OPA to decide `requireHitl`, whereas today it only
returns a boolean.

In addition, `tools/list` queries OPA once per tool, sequentially, and every `tools/call` opens a
new upstream connection.

## Decision

### 1. The console registry becomes the source of truth

A new endpoint, `GET /api/gateway/tool-registry`, called by the gateway without a JWT, with the
same level of protection as `/api/agents/resolve/**` (ADR-006). It is also blocked on the console's
public nginx (`location ^~ /api/gateway/ { return 404; }`). It returns **only enabled and routable
tools** (upstream URL set; if `requiresSecret`, a complete OpenBao location):

```json
{
  "version": "<content hash>",
  "tools": [
    {
      "name": "crm__read_contact",
      "mcpServer": "crm",
      "upstreamUrl": "http://crm-mcp.tools.svc:8080/mcp",
      "description": "…",
      "category": "read",
      "riskLevel": "low",
      "hitlByDefault": false,
      "inputSchema": { },
      "secretInjection": { "vaultPath": "secret/data/crm", "vaultKey": "token", "paramName": "apiKey" }
    }
  ]
}
```

- `ETag` / `If-None-Match` support (304 when unchanged).
- The registry carries the upstream URL and the secret injection configuration (OpenBao path, key
  in the KV secret, name of the injected parameter). These are not secrets; the secret stays in
  OpenBao and is read only by the gateway at call time. Flyway migration V11: `upstream_url`,
  `secret_vault_path`, `secret_vault_key`, `secret_param_name` columns on `tools`. The rule
  `requiresSecret` ⇒ complete location is validated in the domain on creation and update (no SQL
  constraint, so as not to block the migration of existing rows).
- A tool missing from the response (disabled or deleted) is refused by the gateway, whatever
  `allowedTools` says.

### 2. Refresh and fallback

| Parameter | Value | Variable |
|---|---|---|
| Refresh interval | 5 s | `TOOL_REGISTRY_REFRESH_SECONDS` |
| Maximum time the last snapshot is used if the console is unreachable | **60 s** since the last successful refresh | `TOOL_REGISTRY_MAX_STALENESS_SECONDS` |

- The gateway refreshes in the background; requests read the in-memory snapshot.
- Console unreachable: the last snapshot keeps being used for up to 60 s; beyond that, `tools/list`
  returns an empty list and `tools/call` is refused with an explicit error (fail closed). `ERROR`
  log and a `registry-stale` Langfuse span.
- Startup without a snapshot: no tool is exposed until the first load succeeds; `/health` stays
  `ok`, `/ready` returns 503.
- Time for a disable, a "force HITL" or the kill switch to take effect: **≤ 5 s** in nominal
  operation.
- Readiness probe on `/ready`: a gateway with a stale registry leaves the Service. Liveness stays
  on `/health`.
- Agent resolution still happens on every request (unchanged). If it were ever cached, the same
  60 s bound would apply.
- Local development mode without `consoleUrl`: `config.tools` is still read as a fallback, like
  the Rego `legacy_allowlist`. This mode is not supported in Phase 1.

### 3. OPA returns a structured decision

The gateway sends OPA the tool context from the registry (`tool_category`, `tool_risk_level`,
`hitl_by_default`, `mcp_server`) in addition to the agent context. Two rules:

- `data.phaire.mcp.decision` → `{ "allow": bool, "require_hitl": bool, "reasons": [string] }`, used
  by `tools/call`. HITL is triggered if `require_hitl` is true; the default reproduces the current
  behaviour (`require_hitl` = `hitl_by_default`). The `reasons` feed the "OPA justification" shown
  in the HITL request.
- `data.phaire.mcp.visible_tools` → the set of allowed tool names, computed from the registry list
  passed in `input.tools`. Used by `tools/list`: **a single OPA query** instead of one per tool.

`data.phaire.mcp.allow` is kept during the transition.

### 4. Reused upstream connections

One MCP client per upstream, kept open and reused; on failure, the connection is discarded and the
next call reconnects. No automatic retry: a write tool could run twice. Per-call timeout: the MCP
SDK default (60 s). Clients for upstreams that have left the registry are closed on the next
refresh.

## Alternatives Considered

### Console → gateway push (webhook or SSE)
- Pro: almost instant propagation
- Con: a console → gateway channel to open and protect, replicas and missed events to handle, a
  catch-up mechanism needed anyway
- Rejected: polling every 5 s covers the need and stays simple. To reconsider if sub-second
  propagation is required.

### Reading the registry on every request, without a cache
- Pro: never stale
- Con: an extra round trip to the console for every `tools/list` and `tools/call`, tight latency
  coupling
- Rejected.

### Publishing the registry in OPA data (`PUT /v1/data/...`)
- Pro: reuses the policy editor's console → OPA push
- Con: that push is best effort (the database save succeeds even if OPA is unreachable), so silent
  divergence is possible; the upstream URL and secret configuration are not policy
- Rejected.

### Unlimited fallback on the last snapshot
- Pro: maximum availability
- Con: fail open — a tool disabled during a console outage would remain usable indefinitely
- Rejected in favour of the 60 s bound.

### Filtering `allowedTools` in `/resolve` only
- Pro: minimal fix for disabling
- Con: carries neither forced HITL, nor the upstream, nor the secret configuration; the
  configuration file would still be needed
- Rejected.

## Consequences

- The gateway's `config.json` only holds infrastructure (`opaUrl`, `openBaoUrl`, `consoleUrl`); the
  tools ConfigMap goes away in Phase 1.
- Disabling a tool and the kill switch become effective in the gateway within 5 s; the product
  specs are amended ("immediately" → "within 5 seconds").
- A console outage of more than 60 s blocks every tool call. This is already the case in practice,
  since agent resolution fails on every request.
- Calls already in progress (including those waiting for HITL) are not interrupted by a disable;
  the control applies to the next decision.
- A NetworkPolicy does not filter by HTTP path: `/api/gateway/**` has the same internal exposure as
  `/api/agents/resolve/**`. Yet `allow-ingress-from-agents` (`platform` namespace) currently lets
  agent pods reach every `platform` pod, including `console-backend` and the upstream MCP servers.
  The registry holds no secret, but it reveals the upstream URLs. Fixed on 2026-11-24 (ADR-006
  amendment): from `agents`, only `mcp-gateway`, `litellm` and `openbao` are reachable, and the
  backend refuses internal endpoints arriving through the public nginx.
- `mcp-allowlist.rego` exposes `decision` and `visible_tools` (tests in
  `policies/mcp-allowlist_test.rego`). The same policy is carried over to the OPA ConfigMaps and,
  through V11, to the policy pre-seeded in the database, only if it has never been edited in the
  console (`updated_by = 'system'`).
- Deployment order: OPA, then the console (V11), then the gateway. A gateway facing an OPA policy
  without `decision` refuses everything (fail closed).
- Automatic tool discovery from the MCP servers (pre-filling the registry from upstream
  `tools/list`) is out of scope for this ADR and will be handled separately.
- References: ADR-006 (internal permitAll endpoints + NetworkPolicy), ADR-010 (kill switch), a
  study of MCPHub (option C, not published in this repository).
