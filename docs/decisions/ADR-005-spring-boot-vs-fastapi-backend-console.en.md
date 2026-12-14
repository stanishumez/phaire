# ADR-005: Spring Boot 4 for the console backend (vs FastAPI)

> English translation. The original, in French, is [ADR-005-spring-boot-vs-fastapi-backend-console.md](ADR-005-spring-boot-vs-fastapi-backend-console.md).

## Status
Accepted

## Date
2026-05 (Sprint 5)

## Context
The administration console backend needs:
- native WebAuthn/Passkey authentication — no library to wire by hand
- RS256 JWT for the React APIs
- relational persistence (users, refresh tokens, HITL queue, agent catalogue)
- versioned schema migrations
- a HITL queue with automatic expiry and a simple state machine

Two candidates were evaluated: **Spring Boot 4** (Java 21) and **FastAPI** (Python 3.12).

The rest of the stack, Python (demo agent) and TypeScript (MCP Gateway), does not force the
backend into a particular language — the console is an isolated service.

## Decision
Spring Boot 4 / Spring Security 7 / Java 21.

## Alternatives Considered

### FastAPI (Python)
- Pros:
  - same language as the Python demo agent
  - quick to start, little boilerplate
  - typing through Pydantic, native async
- Cons:
  - **no native WebAuthn support** — would need `py_webauthn` or `webauthn` (third-party
    libraries, less mature than Spring Security 7 WebAuthn)
  - CSRF, sessions and the WebAuthn challenge must be wired by hand
  - less suited to hexagonal architectures with a strong domain/infrastructure separation
  - migrations: Alembic is good but less integrated than Flyway with Spring Boot
- Rejected: the cost of integrating WebAuthn correctly in FastAPI outweighs the benefit of a
  single language

### Spring Boot 4 (Java 21)
- Pros:
  - **Spring Security 7 WebAuthn**: `JdbcPublicKeyCredentialUserEntityRepository`,
    `JdbcUserCredentialRepository`, `DefaultWebAuthnRegistrationPageGeneratingFilter` —
    everything is provided, tested and maintained by the Spring team
  - **Spring Security 7 OAuth2 Resource Server**: RS256 JWT in four lines of configuration
  - Flyway natively integrated for migrations
  - natural hexagonal architecture (DI, interfaces, layer separation)
  - Java 21 records for DTOs (no boilerplate)
- Cons:
  - JVM: heavier Docker image (~150 MB JRE alpine vs ~50 MB Python)
  - slower startup (~3 s vs ~0.5 s) — not critical on Kubernetes with a readiness probe
  - Java is more verbose than Python for simple cases
- Chosen

## Consequences
- The backend uses Spring Boot 4.0.x + Spring Security 7.0.x (Jakarta EE 10)
- **Watch the Spring Security 7 breaking changes:** `AntPathRequestMatcher` removed,
  `XorCsrfTokenRequestAttributeHandler` by default (see ADR-003), `@Order` required for multiple
  filter chains (see ADR-001)
- Gradle build (Kotlin DSL) — multi-stage Dockerfile with `eclipse-temurin:21-jdk-alpine` for the
  build and `eclipse-temurin:21-jre-alpine` for the final image (~150 MB)
- If FastAPI were reintroduced (e.g. for an AI analysis microservice attached to the console), it
  would be a separate service — not a replacement for the console backend
