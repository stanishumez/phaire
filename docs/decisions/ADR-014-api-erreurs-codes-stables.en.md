# ADR-014: API errors with stable codes, a language-independent API

> English translation. The original, in French, is [ADR-014-api-erreurs-codes-stables.md](ADR-014-api-erreurs-codes-stables.md).

## Status
Accepted

## Date
2026-12-05

## Context

Internationalising the console (ADR-013) raises the question of the text produced by the backend.

Current state:

- Domain errors are `IllegalArgumentException` or `IllegalStateException` whose message is an
  English sentence (`"Agent not found: …"`, `"An agent with technicalId '…' already exists"`). No
  `@ControllerAdvice` converts them: they go through Spring Boot's default error mechanism.
- The frontend sometimes shows the raw response body (`throw new Error(text || "Failed to create
  agent")` in `api/agents.ts` and `api/tools.ts`). Users may therefore see an English sentence, or
  JSON, in the middle of a French interface.
- The CSV exports (audit, DPO) have technical English headers (`id,requestedAt,agentNamespace,…`)
  and raw values.
- GDPR anonymisation (`DpoUserUseCase`) writes a French label into the data: `"[supprimé RGPD]"`.

The console is not the only API consumer. There are also the MCP Gateway, the n8n nodes (ADR-009)
and audit scripts. None of them has a display language.

## Decision

### 1. The backend translates nothing

The API does not read `Accept-Language`, has no `MessageSource` and returns no text meant to be
shown to end users. Translation happens only in the console.

### 2. RFC 9457 errors with a stable code

A single `@RestControllerAdvice` converts exceptions into `ProblemDetail`
(`application/problem+json`), with a `code` property:

```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "An agent with technicalId 'invoice-reminders' already exists",
  "code": "agent.technical-id-taken",
  "params": { "technicalId": "invoice-reminders" }
}
```

- `code`: a stable kebab-case identifier, prefixed by the aggregate. A code is part of the API
  contract: it is never renamed and never reused for another error.
- `params`: the values to insert into the translated message. Omitted when empty.
- `detail`: an English sentence for logs and integrators. The console never shows it.
- The domain throws a single class, `domain.shared.DomainException`, built with `notFound`,
  `conflict`, `ruleViolation` or `unauthorized`, carrying its `code` and `params`. The
  `@RestControllerAdvice` (`interfaces.rest.ApiExceptionHandler`) maps the kind to the HTTP status:
  404, 409, 422 or 401.
- Standard MVC errors go through `ResponseEntityExceptionHandler`: `MethodArgumentNotValidException`
  gives 400 `validation.failed`, with the invalid fields in `params.fields`. Other 4xx errors
  (unreadable JSON, unsupported method…) give `request.invalid`.
- Any unexpected exception returns a 500 with `code: "internal"` and no `detail`. The stack trace
  is logged on the server. Spring Security exceptions are rethrown to keep the usual 401 and 403.

Current codes:

| Code | Status | `params` |
|---|---|---|
| `agent.not-found` | 404 | `id` or `technicalId` |
| `agent.technical-id-taken` | 409 | `technicalId` |
| `agent.invalid-transition` | 422 | `action` (`approve`, `promote`), `status` |
| `agent.archived` | 422 | — |
| `tool.not-found` | 404 | `id` |
| `tool.name-taken` | 409 | `name` |
| `tool.secret-location-required` | 422 | `name` |
| `hitl.not-found` | 404 | `id` |
| `hitl.already-decided` | 409 | `status` |
| `policy.not-found` | 404 | `id` |
| `user.not-found` | 404 | `id` |
| `auth.invalid-refresh-token` | 401 | — |
| `validation.failed` | 400 | `fields` |
| `request.invalid` | 4xx | — |
| `internal` | 500 | — |

The resolution endpoints called by the MCP Gateway (`/api/agents/resolve/**`) keep their empty-body
404: the gateway only reads the status.

In the console, a single utility, `api/http.ts`, reads `problem+json` and throws an
`ApiError(code, params)`. Screens show `t("errors." + code, params)`, with `errors.internal` as the
default when the code has no translation.

### 3. Exports and data

- **CSV**: headers stay the current technical identifiers, in English. Values stay raw (domain
  codes, ISO 8601 UTC dates). An audit export must be comparable from one period to the next and
  processable by script, whatever the language of the person who ran it.
- **Values written by the system**: the anonymisation label becomes a neutral marker,
  `"[deleted]"`. The console can show a translation when it recognises this marker. Rows already
  anonymised are not migrated.

## Alternatives Considered

### Messages translated in the backend (`MessageSource` + `Accept-Language`)
- For: a single place for messages, and clients without an interface also get readable text.
- Against: translations would be split between two string stores (Java and React), the gateway and
  n8n would have to send a language header they have no use for, and response content would vary,
  making it harder to test and cache.
- Rejected.

### Keep free-form English messages and show them as they are
- For: no change.
- Against: the console would show English in the middle of a French interface, and the frontend
  cannot react to a specific error (for example highlighting the conflicting `technicalId` field)
  without comparing strings.
- Rejected.

### Numeric codes (`E1042`)
- For: short.
- Against: unreadable in logs and code, a lookup table is needed, and collisions between aggregates
  are more likely.
- Rejected in favour of prefixed text codes.

## Consequences

- A new `@RestControllerAdvice` and one domain exception. The business `IllegalArgumentException`
  and `IllegalStateException` of the `agent`, `tool`, `hitl`, `dpo` and `auth` use cases are
  replaced. Domain errors, which used to come out as 500, now have their proper status (404, 409,
  422; 401 for an invalid refresh token).
- `@WebMvcTest` tests (ADR-007) check the status and `code` of error cases, not the `detail` text.
- The n8n nodes and the MCP Gateway can rely on `code`. Previous responses had no defined format,
  so nothing breaks.
- The list of codes is kept in the table above. Each new code is added to `errors.*` in `fr.ts` and
  `en.ts` (ADR-013) in the same PR.
- References: ADR-007 (`@WebMvcTest` tests), ADR-009 (n8n), ADR-013 (console i18n).
