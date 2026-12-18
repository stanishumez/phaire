# Ph<b>AI</b>re

**Autonomy without surrendering authority.**
An executable reference architecture for enterprise AI agent governance.

An open engineering project by Stanis Humez · Apache 2.0 · Self-hosted · Runtime-independent

---

## The problem

AI agents are becoming actors in enterprise information systems. They call models, use tools,
read and write data. Most of them arrive without a framework: nobody keeps a list of which agents
exist, who authorised them, which tools they may use, or what they actually did. Each agent
runtime has its own settings, and they all run with the same privileges as the agent itself.

How can an organisation let agents work autonomously while keeping authority over their
identities, permissions, actions and access to sensitive resources?

## The thesis

Phaire explores one answer, built on three architectural choices:

1. **Governance is independent of the runtime.** Agents keep running where they are
   (LangGraph, Spring AI, n8n, plain scripts). Integrating one means changing three URLs and an
   authentication mechanism, not adopting a framework.
2. **Controls are enforced outside the agent.** A control inside the agent's process is
   configured by whoever deploys the agent and fails with it. Here, network policies block direct
   egress, the MCP Gateway asks the policy engine before every tool call, and the model gateway
   only serves the models it is configured for.
3. **The catalogue is not paperwork, it drives decisions.** An agent missing from the catalogue,
   suspended, or asking for a tool it was not granted is refused at runtime. The governance
   dashboard shows what is actually allowed, not what was declared.

Agents are autonomous in execution; authority stays with the organisation.

## Architecture

```mermaid
flowchart LR
  subgraph agents["Agent runtimes (any)"]
    A1[LangGraph / Spring AI / scripts]
    A2[n8n workflows]
  end

  subgraph plane["Phaire governance plane"]
    C[Console<br/>catalogue · policies · HITL · audit · DPO]
    MCP[MCP Gateway<br/>tool firewall · secret injection]
    LLM[LiteLLM<br/>configured models only]
    OPA[OPA<br/>Rego policies]
    BAO[OpenBao<br/>secrets]
    LF[Langfuse<br/>traces]
  end

  T[Tools / MCP servers]
  M[LLM providers]
  H((Human<br/>approver))

  A1 & A2 -- tool calls --> MCP
  A1 & A2 -- model calls --> LLM
  MCP -- resolve agent, tool registry --> C
  MCP -- decision --> OPA
  MCP -- secret --> BAO
  MCP --> T
  LLM --> M
  MCP -- HITL request --> C
  H -- approve / reject --> C
  MCP & LLM -.-> LF
```

| Component | Role | Built or integrated |
|---|---|---|
| **Console** (`console/`) | Agent catalogue and lifecycle (proposed → approved → production → suspended), AI Act risk classification, tool registry, policy editor, human-in-the-loop queue, audit export, GDPR tools for the DPO, kill switch. Passkey login. English and French UI. | Built (Spring Boot 4, React 19) |
| **MCP Gateway** (`gateway/`) | Resolves the calling agent, asks OPA, holds sensitive calls for human approval, injects secrets server-side, traces every call. | Built (TypeScript) |
| **Policies** (`policies/`) | Model and tool allowlists, structured decisions (allow, require human approval, reasons). | Built (Rego) |
| **n8n nodes** (`n8n-nodes/`) | Run n8n workflows as governed agents. | Built |
| LiteLLM, OPA, OpenBao, Langfuse, Kubernetes | Model gateway, policy engine, secrets, observability, isolation. | Integrated, unmodified |

### Roles, not products

Phaire is a set of roles. Each is filled by one component today, and each can be filled by
another without changing the architecture:

| Role | Question it answers | In Phaire today | Alternatives |
|---|---|---|---|
| Inventory and lifecycle | Which agents and tools exist, who answers for them? | Console (catalogue, tool registry) | Microsoft Entra Agent ID, Databricks Unity AI Gateway registry |
| Policy decision | May this agent do this, now? | OPA (Rego) | Cedar (e.g. Amazon Bedrock AgentCore Policy), OpenFGA |
| Tool enforcement point | Where is the decision imposed on tool calls? | MCP Gateway | Bedrock AgentCore Gateway, Unity AI Gateway, any MCP gateway with external decision and secret injection |
| Model enforcement point | Which models, at what cost? | LiteLLM | Envoy AI Gateway, Kong AI Gateway |
| Credentials | Which key is actually used, for how long? | OpenBao | HashiCorp Vault, cloud secret managers and short-lived cloud credentials, Unity Catalog credential vending for data |
| Network boundary | Can the agent bypass the gateways? | Kubernetes NetworkPolicy | Cilium policies, service mesh, cloud egress controls |
| Evidence | What happened, recorded by whom? | Langfuse traces, console audit | Any OpenTelemetry backend, SIEM |
| Human oversight | Who approves sensitive actions? | Console HITL queue | Harness approval prompts as an early, non-binding layer (ADR-015) |

Whatever fills them, four properties must hold: decisions are enforced outside the agent, the
system fails closed, credentials are short-lived and least-privilege (ADR-017), and the evidence
is kept by a party other than the agent that acted.

## Demo

![Overview: control chain, agent fleet, tool registry and pending human decisions](docs/screenshots/01-dashboard-light.png)

| Human-in-the-loop queue | Agent catalogue |
|---|---|
| ![Tool calls held for a human decision, with agent, environment, risk and arguments](docs/screenshots/06-hitl-light.png) | ![Agents with lifecycle status, risk level and AI Act classification](docs/screenshots/02-agents-light.png) |

More screenshots, in light and dark themes, are in [`docs/screenshots/`](docs/screenshots). The data is fictitious.

```bash
task cluster:up          # local k3d cluster, namespaces, zero-trust network policies
task sprint1 sprint2 sprint3 sprint4 sprint5   # OpenBao → LiteLLM → OPA + Langfuse → MCP Gateway → console
task console:open        # console on http://localhost:8888
```

Then run the scenarios:

| Command | What happens |
|---|---|
| `task demo:agent` | An agent calls an allowed model through LiteLLM; the call is traced in Langfuse. |
| `task demo:agent:blocked` | The same agent asks for a model outside the allowlist and is refused. In this demo the agent asks OPA itself before calling; the binding control is LiteLLM, which does not serve that model (see limitations). |
| `task demo:mcp` | The agent lists its tools (filtered by policy), calls `text__echo` (allowed), calls `data__query` (allowed, the gateway injects a token the agent never sees), then calls `admin__purge`: the gateway holds the call until someone approves or rejects it in the console. |

Suspend the agent in the console, or trigger the kill switch, and run `task demo:mcp` again: every
call is refused.

Requirements: Docker, [k3d](https://k3d.io), kubectl, Helm, [Task](https://taskfile.dev), and a
Gemini API key for the model scenarios (`GEMINI_API_KEY=… task deploy:litellm:secret`).

## Decisions

The reasoning matters as much as the code. Each significant choice is recorded as an
architecture decision record in [`docs/decisions/`](docs/decisions), with its context, the
alternatives considered and the consequences. A few entry points:

- [ADR-006](docs/decisions/ADR-006-hitl-gateway-auth-permitall-networkpolicy.en.md): gateway-to-console calls protected by network policy instead of tokens
- [ADR-009](docs/decisions/ADR-009-n8n-integration-auth-service-token.en.md): governing agents that do not run in Kubernetes
- [ADR-010](docs/decisions/ADR-010-kill-switch-urgence-agents-outils.en.md): an emergency kill switch, with manual reactivation only
- [ADR-012](docs/decisions/ADR-012-registre-outils-source-verite-gateway.en.md): the console's tool registry as the gateway's source of truth, failing closed
- [ADR-015](docs/decisions/ADR-015-positionnement-harnais-agents.en.md): what remains useful if agent harnesses become perfect
- [ADR-016](docs/decisions/ADR-016-open-source-apache2-perimetre-public.en.md): why and how this project is published
- [ADR-017](docs/decisions/ADR-017-droits-cles-derriere-gateway.en.md): what the gateway cannot do about an overly permissive key, and what it does about its own

ADRs are available in English and French ([index](docs/decisions/README.md)); other technical notes are in French. Code, API and UI are English-first.

## Related projects

Phaire is not alone in treating agents as governed identities with controls outside the agent.
How it relates to some of the projects and products in this space (as of December 2026):

- **[Unity Catalog](https://github.com/unitycatalog/unitycatalog)** (open source, LF AI & Data):
  a catalogue for data and AI assets (tables, volumes, functions, models) that governs who may
  read what, vends short-lived storage credentials, and is adding a business ontology served to
  agents over MCP. It governs the data an agent reads; Phaire governs whether an agent may act.
  The two compose: Unity Catalog can sit behind the MCP Gateway as a governed tool, and its
  credential vending is the pattern ADR-017 recommends for keys behind the gateway.
- **Cloud platforms.** Databricks Unity AI Gateway registers MCP servers as Unity Catalog
  securables and routes model and tool traffic through one gateway. Amazon Bedrock AgentCore
  puts a gateway with Cedar policies in front of tools and gives agents their own identities.
  Microsoft Entra Agent ID gives each agent an identity with a human sponsor, lifecycle and
  conditional access. They converge on the same ideas, often with deeper integration, within
  their own ecosystem; several of these features are still in preview.

Phaire's angle is different: self-hosted, independent of any cloud and agent runtime, built
from open components (OPA, OpenBao, LiteLLM, Langfuse), with the reasoning published. Its aim is
to make the architecture visible and reusable, not to replace these products.

## Known limitations and security assumptions

This is an experimental architecture, run as a personal MVP on a single-node k3s cluster.
Read these before trusting it with anything that matters.

- **Model calls are not checked by OPA at the gateway yet.** Tool calls are: the MCP Gateway asks
  OPA before each one. For models, the binding control is LiteLLM's configuration (only listed
  models exist) plus network policies that block direct access to providers. The OPA model policy
  is consulted by the demo agent itself, which shows the policy but is not an enforcement point.
  Wiring LiteLLM to OPA is the next step.
- **The gateway does not reduce what a key can do.** It decides who may use a tool's key and
  when (the agent never sees it), but an allowed call runs with all the key's rights at the
  called service. Give each key the least privilege at the source, prefer short-lived
  credentials from OpenBao, and note that all agents share a tool's key for now (ADR-017).
  The gateway itself reads OpenBao with its Kubernetes service account, limited to
  `secret/data/tools/*`.
- **Network policies are part of the security model.** Some internal endpoints (agent
  resolution, human-approval submission, tool registry) have no token and rely on Kubernetes
  network policies and the console's reverse proxy (ADR-006). Without a CNI that enforces network
  policies, they are exposed.
- **The kill switch does not cut calls already in progress.** It suspends agents and disables
  tools; the gateway refuses new calls. The tool registry is refreshed every 5 seconds.
- **Bounded staleness.** If the console is unreachable, the gateway keeps its last tool registry
  for up to 60 seconds, then refuses every tool call (ADR-012).
- **Policies edited in the console are pushed to OPA on a best-effort basis.** The save succeeds
  even if OPA is unreachable; OPA may then run an older policy until the next push.
- **Console sessions do not survive a restart.** The JWT signing key is generated in memory.
- **No single sign-on yet.** Operators log in with passkeys after a bootstrap login. Enterprise
  SSO and machine identities for agents outside Kubernetes are a proposed decision (ADR-011),
  not implemented. n8n uses a static token.
- **OpenBao must be unsealed manually** after a restart.
- **Development credentials.** The local manifests (`infra/k8s/platform/`) contain throwaway
  passwords: never reuse them outside a local cluster. The production-style manifests
  (`infra/k8s/phase1/`) expect every secret to be created with `kubectl create secret` and use
  `phaire.example.com` as a placeholder domain. The console has no default credentials: set
  `ADMIN_BOOTSTRAP_PASSWORD` and, for n8n, `N8N_API_TOKEN`, or the corresponding logins are refused.
- **No compliance by itself.** Phaire provides mechanisms (inventory, risk classification, human
  oversight, audit trail, data subject requests) that can support GDPR and EU AI Act obligations.
  It does not make an organisation compliant.

## Explore it, challenge it, adapt it

You may never run Phaire as is, and that is fine. Read the ADRs, hand the repository to your own
coding agent, reuse the patterns that fit your infrastructure. [`AGENTS.md`](AGENTS.md) is written
for that: it explains not only what the code does, but why.

Questions, objections and experience reports are welcome in the issues.

## Repository layout

```
console/     Governance console: backend (Spring Boot) and frontend (React)
gateway/     MCP Gateway (TypeScript)
policies/    OPA Rego policies and tests
n8n-nodes/   n8n community node package
agents/      Demo agent (Python) and mock MCP server
infra/       Kubernetes manifests (local k3d and single-node k3s), Helm values, OpenBao scripts
docs/        Architecture decision records and technical notes
```

## License and third-party software

[Apache License 2.0](LICENSE), see [NOTICE](NOTICE). The names "Phaire" and "Netvolution" are
not licensed. Each integrated component keeps its own license. The n8n nodes depend on n8n
packages distributed under n8n's Sustainable Use License, which is not an open source license.

To report a vulnerability, see [SECURITY.md](SECURITY.md).
