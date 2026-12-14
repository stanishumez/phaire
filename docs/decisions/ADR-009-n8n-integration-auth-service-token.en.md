# ADR-009: n8n integration — service token authentication + agent identity by UUID

> English translation. The original, in French, is [ADR-009-n8n-integration-auth-service-token.md](ADR-009-n8n-integration-auth-service-token.md).

## Status

Accepted

## Date

June 2026

## Context

SDD-010 sets the goal: make n8n an agent runtime governed by Phaire. Each n8n workflow must be
treated as an agent registered in the catalogue, with OPA policies, Langfuse tracing and HITL
applied.

The integration has to solve two separate problems with no obvious answer in the existing
architecture:

### Problem 1 — How does n8n authenticate to the console backend?

The console backend is protected by WebAuthn + user JWT (Spring Security). That mechanism is
designed for human sessions — it does not apply to a machine-to-machine call from an n8n package.

The endpoints used by the n8n nodes are:
- `POST /api/n8n/agents` — registering / updating an agent
- `GET /api/n8n/agents/{technicalId}` — governance context
- `POST /api/n8n/events` — business events for the audit trail

### Problem 2 — How does the MCP Gateway identify an n8n agent?

The gateway currently identifies agents through their **Kubernetes ServiceAccount JWT**
(`system:serviceaccount:<namespace>:<name>`). n8n workflows have no Kubernetes ServiceAccount of
their own — they run inside the n8n process, not in a dedicated pod.

## Decision

### n8n → console backend authentication: static `N8N_API_TOKEN`

A static bearer token is generated at installation (`openssl rand -hex 32`), stored in the
`n8n-api-token` k8s secret and injected as an environment variable into `console-backend`.

A new Spring Security filter chain (`@Order(1)`) intercepts `/api/n8n/**` only and validates this
token with `N8nTokenAuthFilter`. On success, it grants `ROLE_N8N` in the security context. The
existing WebAuthn/JWT chains (`@Order(2)` and `@Order(3)`) are not changed.

```java
// Chain @Order(1) — n8n only
http.securityMatcher("/api/n8n/**")
    .addFilterBefore(new N8nTokenAuthFilter(n8nApiToken), ...)
    .authorizeHttpRequests(auth -> auth.anyRequest().hasRole("N8N"));
```

### Agent identity for Tool Call: UUID service token

The `Register Agent` node creates the agent in the catalogue and returns a **service token** (a
UUID v4 stored in the `service_token` column of the `agents` table). Registration is idempotent —
successive runs of the same workflow always return the same token.

The `Tool Call` node uses this service token as `Authorization: Bearer <uuid>` towards the MCP
Gateway.

The gateway detects the UUID format (regex `^[0-9a-f]{8}-[0-9a-f]{4}-...`) and calls
`GET /api/agents/resolve-token/{uuid}` (`permitAll` endpoint, protected by NetworkPolicy). It gets
the agent's full context (agentId, allowedTools, environment, riskLevel) and proceeds with OPA as
usual.

```
n8n workflow
  → Register Agent → serviceToken (UUID)
  → Tool Call (Bearer <uuid>) → MCP Gateway
    → GET /api/agents/resolve-token/{uuid} → console-backend
    → OPA check (allowedTools, status) → upstream MCP server
```

The k8s JWT (ServiceAccount) and service token paths coexist in the gateway — `extractIdentity()`
handles JWTs, `extractServiceToken()` handles UUIDs:

```typescript
// Path A — k8s agents (JWT)
let identity = extractIdentity(authHeader);
// Path B — n8n agents (UUID service token)
if (!identity) identity = await enrichIdentityByServiceToken(token, consoleUrl);
```

## Alternatives Considered

### n8n → console authentication — NetworkPolicy only (permitAll)

- Pros: nothing to implement, consistent with HITL (ADR-006)
- Cons: the n8n endpoints are more sensitive than HITL — `POST /api/n8n/agents` creates and
  modifies agents in the governance catalogue; leaving them open would let any pod in the cluster
  change the catalogue without traceability
- Rejected: the risk of unauthorised catalogue changes is too high, even inside the cluster

### n8n → console authentication — OAuth2 client credentials

- Pros: the M2M standard, interoperable with external identity providers (Keycloak, Zitadel)
- Cons: requires adding an Authorization Server (another component) or extending Spring Security
  OAuth2 in the console — complexity not justified for a single machine consumer in Phase 1
- Rejected: postponed to Phase 2 if the number of M2M integrators grows

### Agent identity — a k8s ServiceAccount dedicated to the n8n instance

- Pros: consistent with the existing architecture; no gateway change needed
- Cons: the whole n8n instance shares a single identity — OPA policies cannot distinguish between
  workflows (a critical workflow and an experimental one would get the same `allowedTools`); n8n
  is not necessarily inside the cluster
- Rejected: not granular enough

### Agent identity — short-lived signed JWT (HMAC or RSA)

- Pros: stateless on the console side (no database lookup to validate); standard in OAuth2
  architectures
- Cons: the gateway must know the signing key to validate locally, or delegate validation to the
  console — the first means sharing a secret, the second amounts to a database lookup; revocation
  is complex (deny list, or short TTL with renewal)
- Rejected: key management complexity brings no value in Phase 1; a UUID with a database lookup is
  simpler and enough at the current scale

### LLM Completion — proxy through the console backend (server-side OPA check)

- Pros: OPA validates the allowed models on the server before calling LiteLLM; centralised
  traceability
- Cons: adds a hop and a proxy endpoint to maintain in the console; LiteLLM already supports
  per-project teams/budgets that can fill this role
- Rejected in Phase 1: the `LlmCompletion` node calls LiteLLM directly with the master key. Model
  validation belongs to the LiteLLM configuration (model groups, budgets). Postponed to Phase 2
  with the team-based LiteLLM features.

## Consequences

- **Governance catalogue**: n8n agents appear in the console exactly like k8s agents — same
  PROPOSED → APPROVED → PRODUCTION lifecycle, same management screen.

- **OPA**: the `mcp-allowlist.rego` policy applies to every agent (k8s and n8n) alike —
  `allowedTools` is checked before each Tool Call.

- **HITL**: n8n Tool Calls that reach a `hitlRequired: true` tool create an approval request in the
  console queue. The `HitlRequest` node polls every 5 seconds. The operator's decision releases or
  rejects the n8n execution.

- **Service token rotation**: no rotation UI in Phase 1. A `kubectl patch` or a new call to
  `POST /api/n8n/agents` (which calls `ensureServiceToken()` — idempotent, does not regenerate an
  existing token) is not enough. Rotation requires deleting and recreating the agent, or a
  dedicated endpoint to be added in Phase 2.

- **LiteLLM**: the `LlmCompletion` node uses the LiteLLM master key stored in the n8n credential.
  In Phase 2, replace it with a LiteLLM virtual key per agent to isolate budgets and logs.

- **Portability**: the `n8n-nodes-phaire` package does not depend on the k8s infrastructure —
  the URLs (console, gateway, LiteLLM) are parameters of the n8n credential. It can work with an
  n8n instance outside the cluster if the endpoints are reachable.
