# ADR-006: Gateway → console HITL authentication — permitAll + Kubernetes NetworkPolicy

> English translation. The original, in French, is [ADR-006-hitl-gateway-auth-permitall-networkpolicy.md](ADR-006-hitl-gateway-auth-permitall-networkpolicy.md).

## Status
Accepted

## Date
2026-06-05

## Context
The MCP Gateway must submit human approval requests to the console (`POST /api/hitl/requests`)
and poll their status (`GET /api/hitl/requests/{id}`).

The gateway runs as a Kubernetes pod in the `platform` namespace, without a user identity: it has
no WebAuthn credentials, no HTTP session, and the passkey flow does not apply to a
machine-to-machine service.

Two structural constraints apply:

1. **The gateway is the sender, not the consumer.** The HITL endpoints are an inbound channel for
   the gateway — protecting them with a console JWT would require the gateway to hold a console
   JWT, which creates a bootstrap problem (who issues the gateway's JWT?).

2. **The console has a single JWT issuer** (RSA key in memory, regenerated at restart). Adding a
   second trust domain (the gateway) would require either a dedicated issuer or a shared secret,
   significantly increasing the attack surface in Phase 0.

## Decision
The two endpoints used by the gateway are declared `permitAll()` in Spring Security:

```java
.requestMatchers(HttpMethod.POST, "/api/hitl/requests").permitAll()
.requestMatchers(HttpMethod.GET,  "/api/hitl/requests/*").permitAll()
```

Protection relies entirely on **Kubernetes NetworkPolicies**:

- The `agents` namespace is `default-deny` for inbound connections.
- Only the `platform` namespace is reachable from `agents`.
- No pod outside the cluster can reach `console-backend` (no `Ingress` exposed).

The rest of the console API (`GET /api/hitl`, `PATCH /api/hitl/{id}/approve`, etc.) remains fully
protected by JWT.

## Alternatives Considered

### Service-account JWT for the gateway
- Pros: defence in depth, traceability per token
- Cons: needs a dedicated JWT issuer (or sharing the console RSA key), secret rotation, extra
  configuration in the gateway — complexity not justified in Phase 0
- Rejected: over-engineering for an in-cluster PoC

### Shared API key (`X-Gateway-Secret` header)
- Pros: simple to implement, no JWT
- Cons: a secret to store (OpenBao is possible but adds a startup dependency), sent in clear in
  the headers (in-cluster TLS mitigates but does not remove this)
- Rejected: NetworkPolicy gives equivalent isolation without another secret to manage

### mTLS between gateway and console
- Pros: strong mutual authentication, a cloud-native standard
- Cons: requires a PKI or a service mesh (Istio/Linkerd), with no added value in Phase 0 on k3d
- Rejected: Phase 1 (Kubernetes on OVH) is the right time to introduce a service mesh

## Consequences
- In Phase 0, HITL security relies on Kubernetes network isolation, not on application
  authentication. This is acceptable for an in-cluster PoC.
- **Phase 1:** revisit this choice if the cluster is multi-tenant or if the console is exposed
  through an Ingress. The recommended option will then be a service-account JWT issued by the
  Kubernetes token controller (`ServiceAccountToken` via the Kubernetes JWKS) or an OpenBao secret.
- `@WebMvcTest` tests must check that `POST /api/hitl/requests` returns 200 without
  authentication (a regression guard against accidentally adding `authenticated()` later).

## Amendment (2026-11-24) — exposure found in Phase 1

The console is exposed through an Ingress (Traefik → `console-frontend` nginx), and that nginx
forwarded all of `/api/` to the backend: the `permitAll` endpoints (`POST /api/hitl/requests`,
`GET /api/hitl/requests/{id}`, `/api/agents/resolve/**`, `/api/agents/resolve-token/**`) were
reachable from the Internet. In addition, the `allow-ingress-from-agents` NetworkPolicy let agents
reach every `platform` pod, including the console, OPA and the upstream MCP servers.

Fixes:
- **nginx** (`console/frontend/nginx.conf`): 404 on these paths and on `/api/gateway/**` (ADR-012);
  `/api/hitl/requests` only accepts `GET` (console list, JWT).
- **Backend** (`InternalEndpoints`): as defence in depth, a request to these endpoints carrying the
  `X-Real-IP` header (set by the public nginx) is refused (`denyAll`), even if nginx let it through.
- **NetworkPolicies**: from `agents`, only `mcp-gateway:3100`, `litellm:4000` and `openbao:8200` are
  reachable (ingress on the `platform` side, egress on the `agents` side).

Application-level authentication of gateway → console calls (ServiceAccount JWT or mTLS) remains
the target; these fixes close the exposure without replacing it.
