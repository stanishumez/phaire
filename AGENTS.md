# AGENTS.md

Guidance for coding agents (and humans) working on or learning from Phaire.
The README says what Phaire is; this file says how the code is organised, how to check a change,
and which rules must not be broken. The reasons behind each rule are in `docs/decisions/`
(ADRs, in English with the French original alongside).

## Map

| Path | What | Stack |
|---|---|---|
| `console/backend` | Governance API: agent catalogue and lifecycle, tool registry, policies, HITL queue, audit, DPO, kill switch, auth | Java 21, Spring Boot 4, Spring Security 7, PostgreSQL, Flyway |
| `console/frontend` | Console UI | React 19, TypeScript, TanStack Router/Query, Vite, i18next |
| `gateway` | MCP Gateway: agent resolution, OPA decision, HITL wait, secret injection, Langfuse traces | TypeScript, MCP SDK |
| `policies` | Rego policies (`phaire.llm`, `phaire.mcp`) and their tests | OPA |
| `n8n-nodes` | n8n community nodes and credentials | TypeScript |
| `agents` | Demo agent and mock MCP server used by the scenarios | Python, TypeScript |
| `infra/k8s/platform` | Local k3d stack (throwaway credentials) | Kubernetes |
| `infra/k8s/phase1` | Single-node k3s stack (secrets created imperatively) | Kubernetes |
| `docs/decisions` | Architecture decision records ADR-001 … ADR-017 (`*.en.md` English, `*.md` French original) | Markdown |

Backend layers (`org.humez.phaire.console`): `domain` (models, repository interfaces, no Spring),
`application` (one use case per class), `infrastructure` (persistence, security, OPA/OpenBao
clients), `interfaces/rest` (controllers, error handling).

## Checking a change

```bash
cd console/backend && ./gradlew test                       # unit + @WebMvcTest
cd console/frontend && npm ci && npm run build             # tsc (incl. translation parity) + Vite
cd gateway && npm ci && npm run typecheck && npm test
cd n8n-nodes && npm ci && npm run build
docker run --rm -v "$PWD/policies:/p" openpolicyagent/opa test /p -v
```

End-to-end scenarios run on a local k3d cluster through `Taskfile.yml` (`task --list`,
`task demo:mcp`).

## Invariants: do not break these

- **Fail closed.** Unknown agent, suspended agent, tool not in the registry, stale registry
  (> 60 s), OPA unreachable: the answer is a refusal, never a pass (ADR-012).
- **Controls live outside the agent.** Do not move a decision into agent-side code or rely on
  the agent's cooperation. A check the agent performs itself is informative, not a control
  (ADR-015).
- **Secrets never reach the agent.** The gateway reads them from OpenBao at call time and
  injects them into the upstream call. No secret in git, `.env` files, logs, traces or API
  responses. Kubernetes secrets are created with `kubectl create secret`. The gateway logs in to
  OpenBao with its service account and may only read `secret/data/tools/*`: never give it a
  broader token (ADR-017).
- **No usable default credentials.** A missing password or token disables the corresponding
  login; never add a fallback value.
- **Internal endpoints stay internal.** `/api/agents/resolve/**`, `/api/hitl/requests` (submit
  and poll) and `/api/gateway/**` have no token by design (ADR-006): they are protected by
  network policies and blocked on the public reverse proxy (`console/frontend/nginx.conf`) and in
  `InternalEndpoints.java`. A new internal endpoint needs all three.
- **Flyway migrations are immutable.** Never edit an existing `V*.sql`; add a new one.
- **The backend never translates.** Errors are RFC 9457 `problem+json` with a stable `code` and
  `params` (`DomainException` → `ApiExceptionHandler`, ADR-014). Adding a code means adding its
  message to both locale files.
- **No hard-coded UI text.** English is the reference (`src/locales/en.ts`), French is typed
  against it (`fr.ts`), and `tsc` fails on a missing key. Use `t()` / `<Trans>`, dates through
  `lib/format.ts`. Domain codes (statuses, risk levels…) stay as codes in the API and are
  translated for display only (ADR-013).

## Conventions

- Controller tests use `@WebMvcTest` with a nested `@TestConfiguration` class `TestSecurityConfig`
  that declares the security filter chain (ADR-007, Spring Boot 4).
- Significant decisions get an ADR (`docs/decisions/ADR-NNN-*.md`: context, decision,
  alternatives, consequences). Write one before changing an invariant above.
- Keep changes small and boring. Prefer the platform (Spring, Kubernetes, OPA) to new
  dependencies.
- A deliberate shortcut with a known ceiling is marked with a `ponytail:` comment naming the
  ceiling and the way out.

## Known gaps

See "Known limitations and security assumptions" in the README. The main one for contributors:
model calls are not yet checked by OPA at the LiteLLM gateway (only tool calls are, at the MCP
Gateway).
