# ADR-007: Tests @WebMvcTest Spring Boot 4 — TestSecurityConfig interne vs import SecurityConfig

> Version anglaise : [ADR-007-spring-boot4-webmvctest-testsecurityconfig.en.md](ADR-007-spring-boot4-webmvctest-testsecurityconfig.en.md).

## Status
Accepted

## Date
2026-06-05

## Context
Spring Boot 4.0 (Spring Framework 7) introduit plusieurs ruptures de compatibilité dans
l'infrastructure de test qui affectent le projet :

**Ruptures API (Spring Boot 4.0) :**

| Ancien (Boot 3.x) | Nouveau (Boot 4.x) |
|---|---|
| `org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest` | `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest` |
| `org.springframework.boot.test.mock.mockito.MockBean` | `org.springframework.test.context.bean.override.mockito.MockitoBean` |
| `jwt().claim("k", "v")` | `jwt().jwt(j -> j.claim("k", "v"))` |
| `testImplementation("spring-boot-starter-test")` seul | + `testImplementation("spring-boot-webmvc-test")` |

**Problème structurel `@WebMvcTest` + `SecurityConfig` :**

`@WebMvcTest` ne charge plus automatiquement les classes `@EnableWebSecurity` du package
principal. Sans sécurité active, le contexte de test applique une configuration par défaut
`permitAll()` sur toutes les routes — ce qui rend invisibles les violations de règles d'accès.

`SecurityConfig` dépend de `JdbcOperations` (repos WebAuthn) et `UserRepository`
(UserDetailsService), qui sont des beans d'infrastructure non chargés par `@WebMvcTest`.
Les mocker via `@MockitoBean` est possible mais fragile : tout ajout futur dans `SecurityConfig`
casse les tests de controllers sans lien apparent.

## Decision
Chaque `@WebMvcTest` qui nécessite une vérification de sécurité embarque une
`@TestConfiguration` interne (`TestSecurityConfig`) annotée `@EnableWebSecurity`, importée
explicitement via `@Import` :

```java
@WebMvcTest(HitlController.class)
@Import(HitlControllerTest.TestSecurityConfig.class)
class HitlControllerTest {

    @TestConfiguration
    @EnableWebSecurity
    static class TestSecurityConfig {

        @Bean
        SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
            http
                .csrf(csrf -> csrf.disable())          // CSRF non testé ici
                .authorizeHttpRequests(auth -> auth
                    .requestMatchers(HttpMethod.POST, "/api/hitl/requests").permitAll()
                    .requestMatchers(HttpMethod.GET,  "/api/hitl/requests/*").permitAll()
                    .anyRequest().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(withDefaults()));
            return http.build();
        }

        @Bean
        JwtDecoder jwtDecoder() {
            // jwt() post-processor injecte le principal directement — le décodeur n'est pas appelé
            return token -> { throw new UnsupportedOperationException("use jwt() post-processor"); };
        }
    }
}
```

Les endpoints JWT-protégés utilisent `SecurityMockMvcRequestPostProcessors.jwt()` :

```java
mvc.perform(patch("/api/hitl/requests/{id}/approve", id)
        .with(jwt().jwt(j -> j.claim("username", "operator"))))
    .andExpect(status().isOk());
```

## Alternatives Considered

### @Import(SecurityConfig.class) + @MockitoBean pour les dépendances
- Pros : teste la vraie `SecurityConfig`, pas une approximation
- Cons : toute modification de `SecurityConfig` (ajout WebAuthn, nouveau bean) peut casser
  des tests controller sans rapport — couplage non souhaité ; `@MockitoBean JdbcOperations`
  masque des erreurs d'initialisation WebAuthn
- Rejeté : fragilité > fidélité pour des tests de couche web

### @SpringBootTest(webEnvironment = MOCK) + exclude datasource
- Pros : contexte complet, teste tout
- Cons : beaucoup plus lent, nécessite d'exclure de nombreuses auto-configurations
  (DataSource, JPA, Flyway, WebAuthn) pour éviter de démarrer une vraie DB
- Rejeté : `@WebMvcTest` est le bon outil pour les tests de couche controller

### Ne pas tester la sécurité dans les tests controller
- Pros : zéro complexité de setup
- Cons : les règles `permitAll` vs `authenticated` sont le comportement observable principal
  de `HitlController` du point de vue du MCP Gateway — ne pas les tester élimine la valeur
  des tests
- Rejeté : ces règles sont exactement ce qu'il faut régresser

## Consequences
- `TestSecurityConfig` doit être maintenu en cohérence avec les règles `SecurityConfig` qui
  concernent les endpoints testés. Ce n'est pas une synchronisation automatique — c'est un
  choix délibéré de tester uniquement les invariants qui comptent pour ce controller.
- Le `JwtDecoder` factice (`throw UnsupportedOperationException`) rend explicite que les tests
  n'exercent pas le décodage JWT réel. `SecurityMockMvcRequestPostProcessors.jwt()` injecte un
  `JwtAuthenticationToken` directement dans le `SecurityContext`, contournant le décodeur.
- CSRF est désactivé dans `TestSecurityConfig` : on teste l'autorisation, pas la protection CSRF.
  Les tests CSRF seraient dupliqués sans valeur ajoutée ici.
