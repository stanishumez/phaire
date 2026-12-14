# ADR-001: Two Spring Security filter chains to separate form login and the JWT resource server

> English translation. The original, in French, is [ADR-001-spring-security-dual-filter-chain.md](ADR-001-spring-security-dual-filter-chain.md).

## Status
Accepted — extended by ADR-009 (a third `@Order(1)` chain for n8n service-to-service authentication)

## Date
2026-05-29

## Context
The console needs several authentication mechanisms side by side:

1. **Form login** — for the one-shot admin bootstrap (registering the first passkey).
   Produces an HTTP session (`JSESSIONID`).
2. **JWT Bearer** — for every React API request. Stateless, no session.
3. **WebAuthn / Passkey** — for end users. Uses the session to keep the challenge, then
   exchanges it for an application JWT.

The problem: Spring Security's `oauth2ResourceServer()` registers a
`BearerTokenAuthenticationEntryPoint` that intercepts *every* unauthenticated request —
including `GET /login` — and returns 401 with `WWW-Authenticate: Bearer`. The browser gets a
401 instead of the login page.

## Decision
Use two `SecurityFilterChain` beans with `@Order`:

**Chain 1 (order 1):** `.securityMatcher("/admin/setup", "/logout")`
- Form login only
- No `oauth2ResourceServer()` → no `BearerTokenAuthenticationEntryPoint`
- CSRF disabled (HTML form, no CORS)

**Chain 2 (order 2):** matches everything else
- WebAuthn + JWT resource server
- CSRF enabled with `CookieCsrfTokenRepository` (for the `/webauthn/register` page)
- Two entry points: `/api/**` → 401 Bearer, everything else → redirect to `/login`

```java
@Bean @Order(1)
SecurityFilterChain sessionFilterChain(HttpSecurity http) throws Exception {
    http.securityMatcher("/admin/setup", "/logout")
        .csrf(csrf -> csrf.disable())
        .formLogin(form -> form
            .loginPage("/admin/setup")
            .loginProcessingUrl("/admin/setup")
            .defaultSuccessUrl("/webauthn/register", true));
    return http.build();
}

@Bean @Order(2)
SecurityFilterChain apiFilterChain(HttpSecurity http) throws Exception {
    http.csrf(csrf -> csrf
            .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
            .ignoringRequestMatchers(req -> req.getServletPath().startsWith("/api/")))
        .oauth2ResourceServer(oauth2 -> oauth2.jwt(withDefaults()))
        .webAuthn(webAuthn -> webAuthn.rpName(rpName).rpId(rpId).allowedOrigins(...))
        .exceptionHandling(ex -> ex
            .defaultAuthenticationEntryPointFor(
                new BearerTokenAuthenticationEntryPoint(),
                request -> request.getServletPath().startsWith("/api/"))
            .defaultAuthenticationEntryPointFor(
                new LoginUrlAuthenticationEntryPoint("/login"),
                AnyRequestMatcher.INSTANCE));
    return http.build();
}
```

## Alternatives Considered

### A single filter chain with /login excluded by hand
- Pros: simpler, one bean
- Cons: `BearerTokenAuthenticationEntryPoint` registers globally, and there is no simple public
  API to exclude a specific path without replacing the entry point
- Rejected: the workaround would be more fragile than an explicit separation

### A `RequestMatcher` on the entry point only
- Pros: a single chain
- Cons: `oauth2ResourceServer()` also registers an `AuthenticationProvider` and a
  `BearerTokenAuthenticationFilter` that interfere with the form-login session
- Rejected: too much coupling with Spring Security internals

## Consequences
- `AntPathRequestMatcher` no longer exists in Spring Security 7 — use lambdas
  `request -> request.getServletPath().startsWith(...)` as `RequestMatcher`
- Chain 2 must use `SessionCreationPolicy.IF_REQUIRED` (not `STATELESS`) to read the session
  created by Chain 1 during the WebAuthn flow
- CSRF must be enabled in Chain 2 so that `DefaultWebAuthnRegistrationPageGeneratingFilter`
  can embed the token in the `/webauthn/register` page
