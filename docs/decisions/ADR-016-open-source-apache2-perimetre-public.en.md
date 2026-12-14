# ADR-016: Open source release under Apache 2.0, public perimeter and a repository with fresh history

> English translation. The original, in French, is [ADR-016-open-source-apache2-perimetre-public.md](ADR-016-open-source-apache2-perimetre-public.md).

## Status
Proposed

## Date
2026-12-14

## Context

Phaire is not meant to be sold. The architecture document already planned an "open source
reference architecture" line (L1). Publishing the code serves the free software community and
gives the articles a verifiable basis: a governance tool earns more trust when people can read it.

The current repository mixes the platform's code with material that must not be published:

- commercial and research documents: product document, studies (ecosystem, MCPHub,
  Auto-Ontology, AI-Infra-Guard, Uber ADR), the offering section of the architecture document,
  presentation, ideas;
- the PDF fonts (commercial licence, redistribution not allowed) and the Netvolution logo;
- values of the real deployment: real domain, public IP address (ADR-008), email address;
- operational security details in `CLAUDE.md` (where the root token and unseal keys are kept).

This material is in the git history: removing it from the tree is not enough. A gitleaks scan of
the full history (67 commits) finds no secret.

Preparation also revealed dangerous public default values in the backend: the bootstrap password
`{noop}changeme-phase0`, the n8n token `n8n-dev-token-change-me`, the PostgreSQL password. The
`ADMIN_BOOTSTRAP_PASSWORD` variable in the manifests was not bound to any Spring property: the
default password also applied in Phase 1.

## Decision

### 1. Apache 2.0 licence

- Patent grant from every contributor, lost in case of an infringement claim: relevant in security
  and AI, and preferred by corporate legal departments.
- Section 6: the licence grants no trademark rights; "Netvolution" and the logo stay reserved
  (`NOTICE`).
- Consistent with the ecosystem (Spring, OPA, Kubernetes) and compatible with every dependency.
- The `n8n-nodes-phaire` package moves from MIT to Apache 2.0. Its n8n dependencies stay under n8n's
  licence (Sustainable Use License, not free software), which the README points out.

### 2. Public perimeter (allowlist)

| Public | Private |
|---|---|
| `console/`, `gateway/`, `policies/`, `n8n-nodes/`, `agents/`, `infra/`, `Taskfile.yml` (without the PDF build) | `docs/produit-*`, `docs/etude-*`, `docs/ecosysteme-*`, `docs/architecture-ai-governance.*` |
| `docs/decisions/` (ADRs) | `docs/idees/`, `presentation/` |
| `docs/design-system.md`, `docs/glossaire-acronymes.md`, `docs/sdd-*.md`, `docs/sprint5-console-technique.md` | `docs/fonts/`, `docs/assets/`, `docs/build/` |
| `README.md` (English), `LICENSE`, `NOTICE`, `SECURITY.md` (from `oss/`) | `CLAUDE.md`, the current French `README.md` |

The real domain, IP and email are replaced at export time with documentation values
(`phaire.example.com`, `203.0.113.10`, `admin@example.com`). A purely technical architecture
document may join the public perimeter later.

### 3. A new public repository with fresh history

- `oss/export.sh <folder>` assembles the public tree from the current commit, applies the
  replacements, refuses the export if any private item remains, then runs gitleaks.
- The public repository starts from a single initial commit. No history rewrite
  (`git filter-repo`): safer, nothing to forget in old commits.
- After publication, development happens in the public repository. This repository becomes private
  and documentary (research, commercial, ideas), with the real deployment values (domain, email) in
  a private deployment overlay.

### 4. No usable default values

- No default for the bootstrap password and the n8n token: when they are not configured, the
  corresponding login is refused (fail closed). The n8n token is compared in constant time.
- `ADMIN_BOOTSTRAP_PASSWORD` is now bound to `phaire.console.admin-bootstrap-password`.
- The PostgreSQL password is mandatory. The Phase 0 manifests (local k3d) keep throwaway
  credentials, flagged as such in the README.
- The console's Langfuse URL is set at build time (`VITE_LANGFUSE_URL`) instead of being hard-coded.

### 5. Positioning, goals and name

- **Positioning**: an *executable reference architecture*, neither a product nor a mere PoC. The
  published value lies as much in the trade-offs (ADRs, known limitations, security assumptions) as
  in the code. The repository is also designed to be read by agents (`AGENTS.md`, ADRs, interface
  contracts).
- **Goals**, in order: the author's credibility, spreading the architectural ideas, exchanges with
  peers (architects, CISOs, platform engineers), partial reuse. Adoption of the full platform and a
  contributor community are not success criteria.
- **Author**: the project is published under Stanis Humez's name (personal GitHub account, renamed
  before publication); Netvolution may appear as the services company.
- **Name: Phaire.** Three readings: *phare* (lighthouse, the landmark), *faire* (to do: an
  architecture you run), and *fair* for an English speaker (authority that stays with the
  organisation and is exercised fairly). The logo highlights the letters *AI* (Ph**AI**re). An
  explicit technical subtitle carries the description and search visibility. It replaces
  "AIGateway", which is confused with existing products and puts forward the relay, the most
  commonplace part (ADR-015).
- **Thesis**: *Autonomy without surrendering authority*: agents are autonomous in execution,
  authority stays with the organisation.

Renaming done before publication: Java packages `org.humez.phaire` (the author's domain),
`n8n-nodes-phaire`, `phaire.*` properties and `PHAIRE_*` variables, `phaire.*` Rego packages
(Flyway migration V13 for stored policies), images, k3d cluster, `phaire.lang` `localStorage` key.
The real Phase 1 deployment domain and the private repository do not change.

## Alternatives Considered

- **MIT**: shorter, but with no patent clause and no explicit trademark exclusion. Nothing more for
  this project.
- **AGPL**: protects against reuse as a closed service, but slows down enterprise adoption.
  Contrary to the goal of a simple contribution.
- **Making the current repository public**: exposes the history (commercial documents, licensed
  fonts, real infrastructure).
- **Rewriting history** (`git filter-repo`): possible, but the slightest omission is published
  forever; the private history has no value for an outside reader.
- **Two repositories kept in sync**: permanent double maintenance, rejected in favour of a single
  switch-over.
- Name: rejected for connotation, banality or collision: Cadastre, Vigie, Livre de bord, Main
  courante, Phare, Opaline, Prisme (PRISM), Amer, Modulor, Fanal (`aquasecurity/fanal`), names
  coined from Latin roots (Mandatys, Custodex…). Availability checked on 2026-12-14: no "Phaire"
  project or brand found by web search, nothing on GitHub or npm; `phaire.com` (2021) and
  `phaire.eu` already registered, `.fr`, `.org`, `.io`, `.ai` apparently free. INPI / EUIPO trademark
  search still to do.

## Consequences

- The `console/frontend/public/bg-*` illustrations are the author's: publishable.
- ADR links to the architecture document become references without a target in the public
  repository.
- The `ADMIN_BOOTSTRAP_PASSWORD` fix must be deployed in Phase 1, and the bootstrap account checked.
- A public `AGENTS.md`, without operational details, is written for the new repository; a
  `CLAUDE.md` imports it.
- ADRs are translated into English (`ADR-NNN-*.en.md`, next to the French original); the public
  README and `AGENTS.md` are in English (consistent with ADR-013). Other technical notes stay in
  French.
- A new ADR is written in one language and translated in the same PR.
