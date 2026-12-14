# ADR-003: Exchanging the WebAuthn session for an application JWT via GET /api/auth/token

> English translation. The original, in French, is [ADR-003-webauthn-session-to-jwt-exchange.md](ADR-003-webauthn-session-to-jwt-exchange.md).

## Status
Accepted

## Date
2026-05-29

## Context
Spring Security 7 WebAuthn (`POST /login/webauthn`) produces an **HTTP session** (`JSESSIONID`
cookie) once the passkey is verified. The JSON response returns `{ redirectUrl, authenticated }`,
not a JWT.

The React console uses **JWT Bearer** tokens for every API request — a stateless architecture
suited to Kubernetes (no session state shared between pods).

The two models are incompatible without a transition layer.

In addition, Spring Security 7 CSRF uses `XorCsrfTokenRequestAttributeHandler`:
- the `XSRF-TOKEN` cookie holds the raw UUID
- the `X-XSRF-TOKEN` header must hold the **XOR-encoded** value (different on every call)
- the JavaScript cannot simply read the cookie to build the header

## Decision

Two dedicated endpoints in `TokenController`:

**1. `GET /api/auth/csrf`** — initialises CSRF and returns the encoded token

```java
@GetMapping("/csrf")
public ResponseEntity<CsrfResponse> csrf(CsrfToken csrfToken) {
    return ResponseEntity.ok(new CsrfResponse(csrfToken.getToken()));
}
```

Spring injects `CsrfToken`, which forces the token to be generated and the cookie to be set.
The returned value is already XOR-encoded — exactly what the `X-XSRF-TOKEN` header must carry.

**2. `GET /api/auth/token`** — exchanges the session for a JWT + refresh token

```java
@GetMapping("/token")
public ResponseEntity<TokenResponse> token(Authentication authentication) {
    if (authentication == null || !authentication.isAuthenticated()
            || authentication instanceof AnonymousAuthenticationToken) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    // issues JWT + refresh token, returns { accessToken, refreshToken }
}
```

**Full flow on the React side:**

```typescript
const { token: csrf } = await fetch('/api/auth/csrf').then(r => r.json());

await fetch('/webauthn/authenticate/options', {
    method: 'POST', headers: { 'X-XSRF-TOKEN': csrf }
});
// ...navigator.credentials.get()...
await fetch('/login/webauthn', {
    method: 'POST', headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': csrf },
    body: JSON.stringify(credential)
});

const { accessToken, refreshToken } = await fetch('/api/auth/token').then(r => r.json());
```

## Alternatives Considered

### A custom `POST /login/webauthn` endpoint returning a JWT directly
- Pros: a single round trip after passkey verification
- Cons: would require replacing Spring Security's `WebAuthnLoginAuthenticationFilter`, or
  chaining it with a custom handler — non-public API, fragile
- Rejected: too much coupling with Spring Security internals

### A custom SessionStrategy storing the JWT in the session
- Pros: transparent for Spring Security
- Cons: mixes two paradigms (session + JWT) in the same layer; hard to test
- Rejected: over-engineering

### Stay with sessions only (no JWT)
- Pros: simpler, no refresh token to manage
- Cons: session state shared between Kubernetes pods means a Redis session store; the Spring
  Security session is a heavy operational dependency for Phase 0
- Rejected: incompatible with the stateless architecture targeted in Phase 1

### Read the raw XSRF-TOKEN cookie value to build the header
- Cons: Spring Security 7 validates the XOR value (BREACH masking) — the raw cookie value fails
  validation even though it represents the same UUID
- Rejected: does not work

## Consequences
- The Spring Security session is short-lived: created by WebAuthn, consumed by
  `/api/auth/token`, then no longer used
- The JWT key is generated in memory at startup — every session is invalidated when the pod
  restarts (acceptable in Phase 0, to be addressed in Phase 1 with a Kubernetes secret)
- The refresh token is stored as a SHA-256 hash in the database and rotated on every use
- `/api/auth/csrf` is reachable without authentication (it starts the login process)
- `/api/auth/token` returns 401 when there is no session — the normal signal that the WebAuthn
  login has not completed yet
