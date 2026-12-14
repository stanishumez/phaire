# ADR-007: Spring Boot 4 @WebMvcTest tests — nested TestSecurityConfig vs importing SecurityConfig

> English translation. The original, in French, is [ADR-007-spring-boot4-webmvctest-testsecurityconfig.md](ADR-007-spring-boot4-webmvctest-testsecurityconfig.md).

## Status
Accepted

## Date
2026-06-05

## Context
Spring Boot 4.0 (Spring Framework 7) introduces several compatibility breaks in the test
infrastructure that affect the project:

**API breaks (Spring Boot 4.0):**

| Old (Boot 3.x) | New (Boot 4.x) |
|---|---|
| `org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest` | `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest` |
| `org.springframework.boot.test.mock.mockito.MockBean` | `org.springframework.test.context.bean.override.mockito.MockitoBean` |
| `jwt().claim("k", "v")` | `jwt().jwt(j -> j.claim("k", "v"))` |
| `testImplementation("spring-boot-starter-test")` alone | + `testImplementation("spring-boot-webmvc-test")` |

**Structural problem with `@WebMvcTest` + `SecurityConfig`:**

`@WebMvcTest` no longer loads the main package's `@EnableWebSecurity` classes automatically.
Without active security, the test context applies a default `permitAll()` configuration to every
route — which hides access-rule violations.

`SecurityConfig` depends on `JdbcOperations` (WebAuthn repositories) and `UserRepository`
(UserDetailsService), infrastructure beans that `@WebMvcTest` does not load. Mocking them with
`@MockitoBean` is possible but fragile: any future addition to `SecurityConfig` breaks controller
tests for no apparent reason.

## Decision
Each `@WebMvcTest` that needs to check security embeds a nested `@TestConfiguration`
(`TestSecurityConfig`) annotated `@EnableWebSecurity`, imported explicitly with `@Import`:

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
                .csrf(csrf -> csrf.disable())          // CSRF not tested here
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
            // the jwt() post-processor injects the principal directly — the decoder is never called
            return token -> { throw new UnsupportedOperationException("use jwt() post-processor"); };
        }
    }
}
```

JWT-protected endpoints use `SecurityMockMvcRequestPostProcessors.jwt()`:

```java
mvc.perform(patch("/api/hitl/requests/{id}/approve", id)
        .with(jwt().jwt(j -> j.claim("username", "operator"))))
    .andExpect(status().isOk());
```

## Alternatives Considered

### @Import(SecurityConfig.class) + @MockitoBean for its dependencies
- Pros: tests the real `SecurityConfig`, not an approximation
- Cons: any change to `SecurityConfig` (WebAuthn, a new bean) can break unrelated controller
  tests — unwanted coupling; `@MockitoBean JdbcOperations` hides WebAuthn initialisation errors
- Rejected: fragility outweighs fidelity for web-layer tests

### @SpringBootTest(webEnvironment = MOCK) + excluded datasource
- Pros: full context, tests everything
- Cons: much slower, requires excluding many auto-configurations (DataSource, JPA, Flyway,
  WebAuthn) to avoid starting a real database
- Rejected: `@WebMvcTest` is the right tool for controller-layer tests

### Not testing security in controller tests
- Pros: zero setup complexity
- Cons: the `permitAll` vs `authenticated` rules are the main observable behaviour of
  `HitlController` from the MCP Gateway's point of view — not testing them removes the value of
  the tests
- Rejected: these rules are exactly what must not regress

## Consequences
- `TestSecurityConfig` must be kept consistent with the `SecurityConfig` rules that concern the
  tested endpoints. This is not an automatic synchronisation — it is a deliberate choice to test
  only the invariants that matter for that controller.
- The dummy `JwtDecoder` (`throw UnsupportedOperationException`) makes it explicit that the tests
  do not exercise real JWT decoding. `SecurityMockMvcRequestPostProcessors.jwt()` injects a
  `JwtAuthenticationToken` directly into the `SecurityContext`, bypassing the decoder.
- CSRF is disabled in `TestSecurityConfig`: the tests check authorisation, not CSRF protection.
  CSRF tests would be duplicated here with no added value.
