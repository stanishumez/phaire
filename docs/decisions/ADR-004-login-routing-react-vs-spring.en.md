# ADR-004: Separate routing for /login (React SPA) and /admin/setup (Spring Security)

> English translation. The original, in French, is [ADR-004-login-routing-react-vs-spring.md](ADR-004-login-routing-react-vs-spring.md).

## Status
Accepted

## Date
2026-05-29

## Context
nginx serves a React SPA with `try_files $uri $uri/ /index.html` — any unknown URL returns
`index.html`. TanStack Router handles `/login` on the client.

Spring Security needs an HTML login page (form login) for the admin bootstrap: entering the
`admin / changeme-phase0` credentials, then a redirect to `/webauthn/register`.

The naive solution — proxying `/login` to Spring Security — creates a conflict:
- Full reload → nginx proxies → Spring Security page ✓
- SPA navigation → TanStack Router intercepts → React LoginPage component ✗ (no Spring Security
  context, no session, the bootstrap flow does not work)

In addition, Spring Security serves its WebAuthn assets under `/login/webauthn.js`,
`/login/webauthn.css`, etc. A `location = /login` (nginx exact match) does not cover these
sub-paths, so they get replaced by `index.html`.

## Decision

Split responsibilities by path:

| Path | Owner | nginx |
|------|-------|-------|
| `/login` | React SPA (TanStack Router) | `try_files /index.html =404` — exact match |
| `/admin/setup` | Spring Security form login | proxy → backend |
| `/login/` (prefix) | Spring Security assets | proxy → backend |
| `/webauthn/` (prefix) | Spring Security WebAuthn | proxy → backend |

Spring Security configured with:
```java
.formLogin(form -> form
    .loginPage("/admin/setup")
    .loginProcessingUrl("/admin/setup")
    .defaultSuccessUrl("/webauthn/register", true))
```

nginx:
```nginx
location = /login {
    try_files /index.html =404;   # exact match — prevents /login/ from triggering a 301
}
location = /admin/setup {
    proxy_pass http://console-backend...;
}
location /login/ {
    proxy_pass http://console-backend...;  # webauthn.js, webauthn.css
}
```

Note: `location /login/` (with a slash) without `location = /login` would make nginx redirect
`/login` → `/login/` with a 301. The exact match `location = /login` short-circuits this.

## Alternatives Considered

### Proxy `/login` to Spring Security and disable the React route
- Pros: a single source of truth for `/login`
- Cons: TanStack Router generates `createRoute({ path: "/login" })` — this component cannot be
  disabled without refactoring the router; SPA navigation (`navigate({ to: "/login" })`) after
  logout would load the React component instead of the Spring Security page
- Rejected: logout would work on a full reload but not with SPA navigation

### Put the bootstrap login page on `/` with state detection
- Pros: no routing confusion
- Cons: complicates the home page logic, mixes two states (bootstrap vs normal use)
- Rejected: over-engineering

### Use a subdomain or a separate port for the bootstrap
- Pros: complete isolation
- Cons: infrastructure complexity out of proportion for a one-shot Phase 0 operation
- Rejected: too heavy

## Consequences
- `/admin/setup` is the path to remember for Spring Security administration (initial bootstrap,
  possibly resetting passkeys in Phase 1)
- Logging out in the SPA (`clearTokens()` + `navigate({ to: "/login" })`) loads the React
  LoginPage component without a full reload
- The Spring Security WebAuthn assets (`/login/webauthn.js`) are served correctly through the
  `location /login/` block even though `/login` is handled by React
- To document in the runbook: if the passkey is lost, go to `/admin/setup`, not `/login`
