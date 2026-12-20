# ADR-018: Solo.io — agentgateway as a candidate data plane, Phaire stays the decision plane

> English translation. The original, in French, is [ADR-018-solo-io-agentgateway-plan-de-donnees.md](ADR-018-solo-io-agentgateway-plan-de-donnees.md).

## Status
Proposed

## Date
2026-12-20

## Context

Solo.io publishes several open source projects that overlap with layers of Phaire:

- **agentgateway** (Linux Foundation in 2025, Agentic AI Foundation project in 2026, Apache 2.0): MCP, A2A and LLM proxy, MCP server federation, OpenAPI to MCP, external authorisation (`extAuthz`), tracing, Kubernetes or standalone deployment;
- **Agent Substrate** (CNCF, 1.0 in November 2026, co-maintained by Google and Solo.io): isolated agent execution (gVisor or microVM), on which Google AX depends;
- **kagent** 1.0 (CNCF Sandbox): Kubernetes harness with HITL and OIDC agent ownership;
- **agentregistry** (contributed to the CNCF in 2026): registry of agents, MCP tools and skills;
- Enterprise editions adding access control, tracing and evaluations.

ADR-015 classes MCP relaying as a commodity and allows adopting a standard gateway if it exposes the same extension points. agentgateway is currently the best candidate for that role. Section 7.4 also plans an A2A Gateway, whose transport agentgateway already covers.

Sources: official agentgateway documentation, Solo.io kagent 1.0 announcement (10 November 2026), Google AX README; detailed analysis in the internal ecosystem study.

## Decision

### 1. Decision plane / data plane separation

Phaire keeps the catalogue, the decision (agent resolution then OPA, fail closed), HITL, OpenBao secret injection, audit and the kill switch. A third-party proxy may carry MCP, A2A and LLM transport if it delegates every decision to Phaire.

### 2. agentgateway is the candidate data plane, subject to a PoC

The PoC passes if:

1. `extAuthz` delegates every tool call to a Phaire decision endpoint, refusing when Phaire is unreachable;
2. a tool subject to HITL cannot run without approval (hypothesis: these tools stay routed to the Phaire gateway, placed behind agentgateway);
3. injected credentials come from OpenBao;
4. OpenTelemetry spans attach to the run's Langfuse trace;
5. an agent cannot reach an MCP server without going through agentgateway (NetworkPolicy);
6. no Enterprise feature is required.

If it fails, the current Phaire gateway remains the data plane. The future A2A Gateway (§7.4) follows the same rule: agentgateway is tested before any A2A transport is built.

### 3. Solo.io's other projects stay under governance

- Agent Substrate and kagent are candidate runtimes. kagent is a harness in the sense of ADR-015: its approvals do not replace the gateway-side decision.
- agentregistry may feed the catalogue with `PROPOSED` entries. It grants no rights.
- agentevals sits with qualification (AI-Infra-Guard), under watch.
- kgateway adds nothing over Traefik.

### 4. No dependency on Enterprise editions

Only projects under Linux Foundation or CNCF governance, licensed Apache 2.0, are considered. Solo.io's Enterprise editions are treated as competition.

## Alternatives considered

- **Ignore Solo.io**: rejected. MCP relaying is becoming a commodity, and maintaining it alone costs effort without strengthening the product (ADR-015).
- **Adopt the full Solo.io stack, Enterprise included**: rejected. Dependency on a US vendor for the layer presented as sovereign, and direct overlap with the console.
- **Replace the Phaire gateway with agentgateway without a PoC**: rejected. HITL and OpenBao injection are not demonstrated by the documentation.

## Consequences

- Public positioning presents Phaire as compatible with agentgateway, not competing on transport.
- Future work: a Phaire decision endpoint usable by `extAuthz` (today the decision is called in-process by the gateway, `gateway/src/policy.ts`), then a PoC on the demo MCP server.
- Commercial risk: Solo.io's Enterprise editions cover part of governance. Phaire's differentiation remains the AI Act catalogue, GDPR evidence and sovereignty.
- Nothing is implemented by this ADR.
