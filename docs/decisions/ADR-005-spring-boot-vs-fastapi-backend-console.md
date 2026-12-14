# ADR-005: Spring Boot 4 pour le backend de la console (vs FastAPI)

> Version anglaise : [ADR-005-spring-boot-vs-fastapi-backend-console.en.md](ADR-005-spring-boot-vs-fastapi-backend-console.en.md).

## Status
Accepted

## Date
2026-05 (Sprint 5)

## Context
Le backend de la console d'administration nécessite :
- Authentification WebAuthn/Passkey native — pas de bibliothèque à intégrer manuellement
- JWT RS256 pour les APIs React
- Persistance relationnelle (users, refresh tokens, HITL queue, agent catalogue)
- Migrations de schéma versionnées
- HITL queue avec expiration automatique et état machine simple

Deux candidats ont été évalués : **Spring Boot 4** (Java 21) et **FastAPI** (Python 3.12).

Le reste du stack Python (agent démo) et TypeScript (MCP Gateway) n'implique pas de cohérence
de langage obligatoire pour le backend — la console est un service isolé.

## Decision
Spring Boot 4 / Spring Security 7 / Java 21.

## Alternatives Considered

### FastAPI (Python)
- Pros :
  - Même langage que l'agent démo Python
  - Démarrage rapide, peu de boilerplate
  - Typage via Pydantic, async natif
- Cons :
  - **Pas de support WebAuthn natif** — nécessiterait `py_webauthn` ou `webauthn` (bibliothèques
    tierces, moins matures que Spring Security 7 WebAuthn)
  - La gestion du CSRF, des sessions, du challenge WebAuthn doit être câblée manuellement
  - Moins adapté aux architectures hexagonales avec forte séparation domain/infrastructure
  - Migrations : Alembic est bon mais moins intégré que Flyway avec Spring Boot
- Rejeté : le coût d'intégration WebAuthn correct en FastAPI est supérieur à l'avantage
  de la cohérence de langage

### Spring Boot 4 (Java 21)
- Pros :
  - **Spring Security 7 WebAuthn** : `JdbcPublicKeyCredentialUserEntityRepository`,
    `JdbcUserCredentialRepository`, `DefaultWebAuthnRegistrationPageGeneratingFilter` — tout
    est fourni, testé, maintenu par l'équipe Spring
  - **Spring Security 7 OAuth2 Resource Server** : JWT RS256 en 4 lignes de configuration
  - Flyway intégré nativement pour les migrations
  - Architecture hexagonale naturelle (DI, interfaces, séparation des couches)
  - Records Java 21 pour les DTOs (pas de boilerplate)
- Cons :
  - JVM : image Docker plus lourde (~150 MB JRE alpine vs ~50 MB Python)
  - Démarrage plus lent (~3s vs ~0.5s) — non critique en Kubernetes avec readiness probe
  - Verbosité Java supérieure à Python pour les cas simples
- Retenu

## Consequences
- Le backend utilise Spring Boot 4.0.x + Spring Security 7.0.x (Jakarta EE 10)
- **Attention aux breaking changes Spring Security 7 :** `AntPathRequestMatcher` supprimé,
  `XorCsrfTokenRequestAttributeHandler` par défaut (voir ADR-003), `@Order` obligatoire pour
  les filter chains multiples (voir ADR-001)
- Build Gradle (Kotlin DSL) — Dockerfile multi-stage avec `eclipse-temurin:21-jdk-alpine`
  pour le build, `eclipse-temurin:21-jre-alpine` pour l'image finale (~150 MB)
- Si FastAPI devait être réintroduit (ex: pour un microservice d'analyse IA intégré à la
  console), il serait un service séparé — pas un remplacement du backend console
