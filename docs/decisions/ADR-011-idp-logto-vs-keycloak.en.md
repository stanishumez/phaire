# ADR-011: Identity provider — Logto (vs Keycloak)

> English translation. The original, in French, is [ADR-011-idp-logto-vs-keycloak.md](ADR-011-idp-logto-vs-keycloak.md).

## Status
Proposed (Phase 2 target — not implemented in Phase 1)

## Date
2026-06-29

## Context

In Phase 1, two identity mechanisms coexist and are handled separately:

- **Human authentication** to the console: passkeys (WebAuthn) as the first factor, sessions
  exchanged for an RS256 JWT (see ADR-003). No enterprise SSO.
- **Machine identity of agents**: k8s agents are resolved from their Kubernetes ServiceAccount
  (`GET /api/agents/resolve/{technicalId}`, see ADR-006), n8n agents through a static UUID service
  token (`GET /api/agents/resolve-token/{uuid}`, see ADR-009).

Phase 2 introduces two new requirements, identified as out of scope for Phase 1 (see the product
document §14.2 and the architecture document §10.4):

1. **OIDC SSO** to federate console authentication with the customer's enterprise directories
   (Entra ID, Google Workspace, Okta, or any OIDC/SAML IdP), alongside passkeys.
2. **Unified machine identity (M2M)** for agents that do not live in the cluster (n8n, third-party
   agents, external scripts), today on static tokens, moving to an OAuth 2.1 standard — scoped,
   expiring tokens that OPA can verify.

Structuring constraints:
- **Sovereignty**: the IdP must be open source and self-hostable on the OVH k3s cluster (no
  dependency on a non-European identity SaaS in the nominal path).
- **Standards**: OIDC / OAuth 2.1 on both the human and the machine side, to stay interoperable
  with the Spring Security 7 resource server already in place and with OPA.
- **Multi-tenant**: compatible with the Phase 2 single-tenant → multi-tenant decision
  (architecture §2.5).
- **No substitution**: the IdP establishes *who* the caller is; it replaces neither OPA (fine-grained
  policy, *what*) nor OpenBao (secrets).

Two candidates were evaluated: **Logto** and **Keycloak**.

## Decision

**Logto** is chosen as the Phase 2 target identity provider, self-hosted on the cluster.
**Keycloak** is kept as the fallback: both speak OIDC/OAuth, so switching stays cheap if Logto
turns out to be unsuitable on an engagement.

Scope of the decision:
- Logto provides **human SSO** for the console (OIDC), alongside — not instead of — WebAuthn
  passkeys.
- Logto issues **M2M machine identities** (client credentials flow) for **non-Kubernetes** agents
  only.
- Agents **running in the cluster** keep the ServiceAccount → SPIFFE/SPIRE path (architecture
  §5.2), better aligned with cryptographic workload identity than a `client_id`/`client_secret`
  pair. They are not migrated to `client_credentials`.

## Alternatives Considered

### Logto
- Pros:
  - **First-class M2M**: machine-to-machine applications (`client_id`/`client_secret`, client
    credentials flow with `resource` + `scope`) are a first-class concept, directly usable for the
    identity of non-k8s agents.
  - **First-class multi-tenancy**: *organizations* + *organization tokens* map one-to-one onto the
    per-tenant isolation targeted in Phase 2.
  - OAuth 2.1, OIDC and SAML; prebuilt enterprise SSO connectors (Entra ID, Google Workspace, Okta)
    + custom OIDC/SAML.
  - Modern developer experience, clear REST API, light configuration.
  - Open source, self-hostable (PostgreSQL) → compatible with sovereignty.
- Cons:
  - A younger project than Keycloak; less established track record with large or regulated
    organisations.
  - Fine-grained authorisation less rich than Keycloak's Authorization Services / UMA — not
    blocking, since fine-grained authorisation stays with OPA.
- Chosen

### Keycloak
- Pros:
  - Very mature, proven in regulated environments — a credibility argument with a CISO.
  - Native fine-grained authorisation (Authorization Services, UMA), broad protocol coverage, large
    ecosystem.
  - A *service accounts* / `client_credentials` model is also available for M2M.
  - Open source, self-hostable → compatible with sovereignty.
- Cons:
  - Heavier to operate (JVM, memory footprint, configuration), plainer developer experience.
  - M2M and multi-tenancy are possible but less first-class than in Logto (realms ≠ lightweight
    organizations).
- Rejected as the target, **kept as the fallback**: both are OIDC/OAuth compliant, so substitution
  is cheap.

### No dedicated IdP (status quo: passkeys + home-made tokens)
- Pro: nothing new to deploy or operate.
- Con: no enterprise SSO (blocking for Phase 2 customer integration); static agent tokens that are
  non-standard, non-expiring, hard to scope and to audit.
- Rejected: covers neither Phase 2 requirement.

## Consequences

- **A new stateful component** on the cluster: Logto + its dedicated PostgreSQL, to deploy, back up
  and secure (NetworkPolicies, TLS).
- **Console**: the Spring Security 7 backend (already a JWT resource server) adds an OIDC login
  flow next to the WebAuthn flow; login routing will have to choose between passkey and SSO (an
  extension of the ADR-004 logic).
- **Non-k8s agents**: static tokens (n8n bearer, UUID) migrate to OAuth M2M tokens. Agent
  resolution in the gateway moves to validating a JWT (`sub`, `scope`, `aud` claims) instead of an
  opaque token; OPA consumes these claims.
- **M2M secret**: the `client_secret` is a long-lived static secret — it must be stored in OpenBao
  and rotated, which creates an accepted tension with the "no static secret" principle (mitigated
  for k8s agents, which stay on workload identity).
- **Multi-tenancy**: Logto *organizations* become the basis for tenant isolation if the managed
  multi-tenant scenario is opened (architecture §2.5).
- **Upstream dependency risk**: mitigated by OIDC/OAuth being standard and by Keycloak kept as an
  interchangeable fallback.
- **Not implemented in Phase 1**: the decision is activated at the first Phase 2 engagement
  (architecture §15.3). To be moved to `Accepted` when deployment starts, or revised if the
  engagement requires the customer's existing IdP.

## References
- Architecture document: §5.2 (workload identity), §10.4 (identity provider — candidate
  component), §13.2 (console authentication), §15.3 (Phase 2). Not published in this repository.
- Phase 1 product document: §14.2 (out of scope, Phase 2). Not published in this repository.
- Related ADRs: ADR-003 (session → JWT exchange), ADR-004 (/login routing), ADR-006 (HITL auth
  permitAll + NetworkPolicy), ADR-009 (n8n integration — UUID service token).
