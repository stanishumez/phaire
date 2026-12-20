# Architecture decision records

Each significant choice is recorded here with its context, the alternatives considered and its consequences. ADRs are written in French and translated into English; both versions are kept side by side.

| ADR | Decision | Status | Original |
|---|---|---|---|
| [ADR-001](ADR-001-spring-security-dual-filter-chain.en.md) | Two Spring Security filter chains to separate form login and the JWT resource server | Accepted | [FR](ADR-001-spring-security-dual-filter-chain.md) |
| [ADR-002](ADR-002-webauthn-ids-text-not-bytea.en.md) | WebAuthn ID columns as TEXT (not BYTEA) in PostgreSQL | Accepted | [FR](ADR-002-webauthn-ids-text-not-bytea.md) |
| [ADR-003](ADR-003-webauthn-session-to-jwt-exchange.en.md) | Exchanging the WebAuthn session for an application JWT via GET /api/auth/token | Accepted | [FR](ADR-003-webauthn-session-to-jwt-exchange.md) |
| [ADR-004](ADR-004-login-routing-react-vs-spring.en.md) | Separate routing for /login (React SPA) and /admin/setup (Spring Security) | Accepted | [FR](ADR-004-login-routing-react-vs-spring.md) |
| [ADR-005](ADR-005-spring-boot-vs-fastapi-backend-console.en.md) | Spring Boot 4 for the console backend (vs FastAPI) | Accepted | [FR](ADR-005-spring-boot-vs-fastapi-backend-console.md) |
| [ADR-006](ADR-006-hitl-gateway-auth-permitall-networkpolicy.en.md) | Gateway → console HITL authentication — permitAll + Kubernetes NetworkPolicy | Accepted | [FR](ADR-006-hitl-gateway-auth-permitall-networkpolicy.md) |
| [ADR-007](ADR-007-spring-boot4-webmvctest-testsecurityconfig.en.md) | Spring Boot 4 @WebMvcTest tests — nested TestSecurityConfig vs importing SecurityConfig | Accepted | [FR](ADR-007-spring-boot4-webmvctest-testsecurityconfig.md) |
| [ADR-008](ADR-008-phase1-infra-ovh-k3s-ingress-tls.en.md) | Phase 1 infrastructure — OVH Public Cloud, single-node k3s, Boot from Volume, TLS Ingress | Accepted | [FR](ADR-008-phase1-infra-ovh-k3s-ingress-tls.md) |
| [ADR-009](ADR-009-n8n-integration-auth-service-token.en.md) | n8n integration — service token authentication + agent identity by UUID | Accepted | [FR](ADR-009-n8n-integration-auth-service-token.md) |
| [ADR-010](ADR-010-kill-switch-urgence-agents-outils.en.md) | Emergency kill switch — suspend all agents and disable all tools | Accepted | [FR](ADR-010-kill-switch-urgence-agents-outils.md) |
| [ADR-011](ADR-011-idp-logto-vs-keycloak.en.md) | Identity provider — Logto (vs Keycloak) | Proposed | [FR](ADR-011-idp-logto-vs-keycloak.md) |
| [ADR-012](ADR-012-registre-outils-source-verite-gateway.en.md) | The console's tool registry as the MCP Gateway's source of truth | Proposed | [FR](ADR-012-registre-outils-source-verite-gateway.md) |
| [ADR-013](ADR-013-i18n-console-frontend.en.md) | Console internationalisation (frontend) | Accepted | [FR](ADR-013-i18n-console-frontend.md) |
| [ADR-014](ADR-014-api-erreurs-codes-stables.en.md) | API errors with stable codes, a language-independent API | Accepted | [FR](ADR-014-api-erreurs-codes-stables.md) |
| [ADR-015](ADR-015-positionnement-harnais-agents.en.md) | Positioning relative to agent harnesses — Phaire as the source of policy, harnesses as secondary enforcement points | Proposed | [FR](ADR-015-positionnement-harnais-agents.md) |
| [ADR-016](ADR-016-open-source-apache2-perimetre-public.en.md) | Open source release under Apache 2.0, public perimeter and a repository with fresh history | Proposed | [FR](ADR-016-open-source-apache2-perimetre-public.md) |
| [ADR-017](ADR-017-droits-cles-derriere-gateway.en.md) | Rights of the keys behind the gateway — least privilege for the gateway and at the source | Accepted (§1), proposed (§2–4) | [FR](ADR-017-droits-cles-derriere-gateway.md) |
| [ADR-018](ADR-018-solo-io-agentgateway-plan-de-donnees.en.md) | Solo.io — agentgateway as a candidate data plane, Phaire stays the decision plane | Proposed | [FR](ADR-018-solo-io-agentgateway-plan-de-donnees.md) |
