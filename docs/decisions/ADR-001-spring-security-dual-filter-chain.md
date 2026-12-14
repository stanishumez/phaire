# ADR-001: Deux filter chains Spring Security pour séparer form login et JWT resource server

> Version anglaise : [ADR-001-spring-security-dual-filter-chain.en.md](ADR-001-spring-security-dual-filter-chain.en.md).

## Status
Accepted — étendu par ADR-009 (ajout d'une 3ème chain `@Order(1)` pour l'auth n8n service-to-service)

## Date
2026-05-29

## Context
La console nécessite deux mécanismes d'authentification coexistants :

1. **Form login** — pour le bootstrap admin one-shot (enregistrement du premier passkey).
   Produit une session HTTP (`JSESSIONID`).
2. **JWT Bearer** — pour toutes les requêtes API React. Stateless, pas de session.
3. **WebAuthn / Passkey** — pour les utilisateurs finaux. Utilise la session pour persister le
   challenge, puis échange contre un JWT applicatif.

Le problème : Spring Security `oauth2ResourceServer()` enregistre un
`BearerTokenAuthenticationEntryPoint` qui intercepte *toutes* les requêtes non-authentifiées —
y compris `GET /login` — et retourne 401 avec `WWW-Authenticate: Bearer`. Le navigateur reçoit
un 401 à la place de la page de login.

## Decision
Utiliser deux `SecurityFilterChain` avec `@Order` :

**Chain 1 (order 1) :** `.securityMatcher("/admin/setup", "/logout")`
- Form login uniquement
- Pas de `oauth2ResourceServer()` → pas de `BearerTokenAuthenticationEntryPoint`
- CSRF désactivé (formulaire HTML, pas de CORS)

**Chain 2 (order 2) :** matche tout le reste
- WebAuthn + JWT resource server
- CSRF activé avec `CookieCsrfTokenRepository` (pour la page `/webauthn/register`)
- Double entry point : `/api/**` → 401 Bearer, reste → redirect `/login`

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

### Une seule filter chain avec exclusion manuelle de /login
- Pros : plus simple, un seul bean
- Cons : `BearerTokenAuthenticationEntryPoint` s'enregistre globalement et il n'existe pas
  d'API publique simple pour l'exclure d'un path spécifique sans remplacer l'entry point
- Rejeté : la solution de contournement serait plus fragile que la séparation explicite

### `RequestMatcher` sur l'entry point uniquement
- Pros : une seule chain
- Cons : `oauth2ResourceServer()` enregistre aussi un `AuthenticationProvider` et un filtre
  `BearerTokenAuthenticationFilter` qui interferent avec la session form-login
- Rejeté : trop de couplage interne avec l'implémentation Spring Security

## Consequences
- `AntPathRequestMatcher` n'existe plus en Spring Security 7 — utiliser des lambdas
  `request -> request.getServletPath().startsWith(...)` comme `RequestMatcher`
- La Chain 2 doit utiliser `SessionCreationPolicy.IF_REQUIRED` (pas `STATELESS`) pour pouvoir
  lire la session créée par la Chain 1 lors du flow WebAuthn
- Le CSRF doit être activé dans la Chain 2 pour que `DefaultWebAuthnRegistrationPageGeneratingFilter`
  puisse embarquer le token dans la page `/webauthn/register`
