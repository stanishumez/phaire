# ADR-013: Console internationalisation (frontend)

> English translation. The original, in French, is [ADR-013-i18n-console-frontend.md](ADR-013-i18n-console-frontend.md).

## Status
Accepted

## Date
2026-12-05

## Context

The React console is French-only. Nothing was planned for translation:

- hard-coded text in the JSX of 14 files (`console/frontend/src/routes`, `components`), including
  in attributes (`title`, `placeholder`, `aria-label`) and `prompt()` calls;
- dates hard-formatted with `"fr-FR"` (4 occurrences);
- plurals hacked by concatenation (`outil{n > 1 ? "s" : ""} activé{…}`, `entrée(s)`), which do not
  carry over to another language;
- `index.html` declares `lang="fr"`.

An English version is needed for non-French-speaking customers and prospects and for English
material (articles, demonstrations). The English screenshots of December 2026 were taken on a
throwaway branch (`capture/english-ui`) that replaced the strings one by one, which cannot be
maintained.

The product targets the European market beyond France: the console should have been designed in
English first. This ADR restores that choice.

Target languages: **English (reference and default language) and French**. Other European
languages may be added, with no commitment today.

## Decision

### 1. Library: `i18next` + `react-i18next`

- Translations are TypeScript modules, one per language, imported statically and included in the
  bundle: `src/locales/en.ts` (`export const en = { … } as const`), the reference, and
  `src/locales/fr.ts`, typed `Translations`, the same structure as `en` with `string` values. No
  HTTP loading, no i18next backend: for two languages and a console of about fifteen screens,
  on-demand loading is not worth a "translations loading" state.
- Keys are typed by augmenting the `i18next` module (`CustomTypeOptions.resources`, from `en`). A
  missing key is therefore a `tsc` error.
- Keys follow the screens: `nav.*`, `dashboard.*`, `agents.*`, `agentDetail.*`, `tools.*`,
  `hitl.*`, `policies.*`, `audit.*`, `dpo.*`, `killSwitch.*`, `login.*`, and `common.*` for shared
  strings (`cancel`, `save`, `loading`, `yes`, `no`, `unknownError`).
- `fallbackLng` is `en`: a string missing from a translation is shown in English.
- Plurals use the i18next suffixes (`_one` / `_other`), backed by `Intl.PluralRules`. Every current
  plural concatenation is removed.
- Rich text (links inside a sentence, for example "No agents registered. *Declare a first agent*")
  goes through the `<Trans>` component.

### 2. Choosing the language

Resolution order:

1. the preference saved by the user in `localStorage` (`phaire.lang`);
2. the browser language (`navigator.languages`), if supported;
3. English.

A language selector is added at the bottom of the sidebar, next to the theme selector, following
`lib/theme.ts`. It is also shown on the login page. When the language changes,
`document.documentElement.lang` is updated.

A browser set to French therefore gets the console in French without any user action; any other
browser gets it in English.

The preference is not stored on the server. With OIDC SSO (ADR-011), the ID token's `locale` claim
could serve as the default. This is not needed today.

### 3. Dates, numbers and durations

- A single module, `lib/format.ts`, exposes `formatDateTime`, `formatDate`, `formatTime` and
  `formatRelative`. It relies on `Intl.DateTimeFormat` and `Intl.RelativeTimeFormat` with the
  current language. No `"fr-FR"` and no argument-less `toLocale*String()` may remain in components.
- The dashboard's `relTime` function ("5 min ago") is replaced by `formatRelative`.
- The time zone stays the browser's. CSV exports stay in ISO 8601 UTC (ADR-014).

### 4. Domain codes: translated display, unchanged code

Domain codes (`PROPOSED`, `APPROVED`, `PRODUCTION`, `SUSPENDED`, `ARCHIVED`, `LOW` to `CRITICAL`,
`DEV` / `STAGING` / `PRODUCTION`, `NONE` to `PROHIBITED`, `FULL` / `PSEUDONYMISED` /
`METADATA_ONLY`, tool categories, HITL statuses) remain the values exchanged with the API, OPA and
the audit exports. They do not change.

Their display is translated everywhere, badges included, through `enum.<type>.<CODE>` keys:
`enum.agentStatus.APPROVED` → "Approved" / "Homologué", `enum.riskLevel.HIGH` → "High" / "Élevé".
The badge carries the raw code as its `title` (tooltip), so that an operator can relate it to a
Rego policy, a Langfuse trace or an export row.

Since TypeScript types for the codes already exist (`AgentStatus`, `RiskLevel`, `ToolCategory`…),
a `Record<AgentStatus, string>` object in the translations makes a forgotten value detectable by
`tsc`.

### 5. What is not translated

- **Content entered by users** (agent and tool names and descriptions, policy labels, Rego code)
  is shown as entered. The console does not manage several language versions of it.
- **Proper nouns and technical terms**: Phaire, Kill Switch, HITL, OPA, MCP, Langfuse, passkey.
- **The `/admin/setup` page served by Spring** (ADR-004): it is only used once, to create the first
  account.

### 6. Checks

- Language parity: since `fr.ts` is typed `Translations`, a key missing from or extra in `fr.ts` is
  a `tsc -b` error, already run by `npm run build`. No dedicated test is needed.
- Literal text left in the JSX is caught in code review. The frontend has no ESLint today; if
  ESLint is introduced, the `i18next/no-literal-string` rule (in `jsx-text-only` mode) will be
  enabled.
- A missing key is a `tsc` error; a missing French value cannot exist (parity enforced by the type).

## Alternatives Considered

### Lingui
- For: automatic message extraction, compiled catalogues, small bundle, ICU syntax.
- Against: requires a Babel or SWC macro in the Vite build and an extract-and-compile step in the
  development cycle and CI.
- Rejected: for two languages and about 300 strings, that tooling does not pay for itself. To
  reconsider if external translators join the project (PO format).

### FormatJS (`react-intl`)
- For: full ICU MessageFormat, built on `Intl`.
- Against: a more verbose API (`<FormattedMessage id=… />`, `intl.formatMessage`) and less direct
  key typing.
- Rejected.

### Paraglide (inlang)
- For: messages compiled into typed functions, unused translations removed.
- Against: needs an extra compiler and Vite plugin, a younger ecosystem.
- Rejected.

### French as the reference and default language
- For: it is the current language of the team and of the first customers.
- Against: the product targets Europe; a non-French-speaking prospect would land on French by
  default, and the technical reference (keys, source texts, API messages, pre-seeded data) would
  stay split between two languages.
- Rejected: English is the reference; French is a first-class translation, selected automatically
  for French-speaking browsers.

### Showing raw domain codes in badges
- For: a single vocabulary across the console, the API, OPA and the exports.
- Against: `PSEUDONYMISED` or `LIMITED_RISK` in capitals in a translated interface is hard to read
  for a business owner or a DPO.
- Rejected: the code stays available in the tooltip.

### Two separate builds, one per language
- For: no i18n code at runtime.
- Against: two images to deploy, and no way to switch language without reloading from another URL.
- Rejected.

### Automatic browser translation
- For: no development.
- Against: quality depends on the browser, business terms are mistranslated (HITL, "put into
  production"), and the result is not fit for a commercial product.
- Rejected.

## Consequences

- New production dependency: `i18next` and `react-i18next`. No new development tool.
- The 14 screen and component files containing text are modified. The English strings of the
  `capture/english-ui` branch are the basis for `en.ts`; the current French strings become `fr.ts`.
- `index.html` declares `lang="en"`; the value is corrected at runtime according to the chosen
  language.
- Any new UI string must be added to both files in the same PR. `tsc` checks parity.
- Error messages returned by the API are translated in the frontend from a stable code (ADR-014).
  They are no longer shown raw.
- Pre-seeded data moves to English: a Flyway migration V12 renames the labels of the
  `llm-allowlist` and `mcp-allowlist` policies and translates the Rego comment, only if the policy
  has never been edited (`updated_by = 'system'`, same rule as V11). Existing migrations are not
  modified (Flyway checksum).
- Demonstration data is in English by default; a French data set, if needed, is a data script, not
  a migration.
- References: ADR-004 (`/admin/setup` page), ADR-011 (OIDC, `locale` claim), ADR-014 (API error
  contract).
