# Sprint 5 — Console d'administration : état d'avancement et notes techniques

> Dernière mise à jour : juin 2026 — Sprint 5 terminé

## Vue d'ensemble

Le Sprint 5 livre la console d'administration minimale de la plateforme Phaire : une interface React
sécurisée par passkey (WebAuthn), backed par un Spring Boot 4 exposant une API REST protégée par JWT.

---

## Ce qui est en production

### Phase 1 — OVH k3s (actuel)

| Composant | Image | URL |
|---|---|---|
| `console-frontend` | `ghcr.io/stanishumez/console-frontend:phase1` | `https://console.phaire.example.com` |
| `console-backend` | `ghcr.io/stanishumez/console-backend:phase1` | interne :8080 |
| PostgreSQL (partagé) | `postgres:16` | interne :5432 (PVC 3Gi) |

> Note : `nginx.conf` utilise `$http_x_forwarded_proto` (et non `$scheme`) pour que Spring Security reçoive HTTPS derrière Traefik TLS — essentiel au bon fonctionnement WebAuthn.

### Phase 0 — k3d local (référence)

| Composant | Image | Namespace | Port interne |
|---|---|---|---|
| `console-backend` | `phaire/console-backend:phase0` | `platform` | 8080 |
| `console-frontend` | `phaire/console-frontend:phase0` | `platform` | 80 |
| PostgreSQL (partagé) | `postgres:16` | `platform` | 5432 |

Accès local : `task console:open` → `http://localhost:8888`

### Frontend (React)

- **Framework** : React 19 + TypeScript + Vite
- **UI** : Tailwind CSS v4 + ShadCN UI
- **Routing** : TanStack Router (type-safe, SSR-ready)
- **Data fetching** : TanStack Query (cache + invalidation automatique)
- **Auth** : `@simplewebauthn/browser` côté client

Pages disponibles :

| Route | Composant | Description |
|---|---|---|
| `/login` | `LoginPage` | Authentification passkey — appelle Spring Security nativement |
| `/` | `DashboardPage` | Tableau de bord (métriques globales) |
| `/hitl` | `HitlQueue` | File des demandes d'approbation humaine |
| `/agents` | `AgentsPage` | Inventaire des agents enregistrés |
| `/traces` | `TracesPage` | Traces LLM relayées depuis Langfuse |
| `/admin/setup` | Spring Security | Bootstrap one-shot (form login → enregistrement passkey) |

Protection des routes : `beforeLoad` dans TanStack Router vérifie `sessionStorage['access_token']` ;
redirect vers `/login` si absent.

### Backend (Spring Boot 4 / Spring Security 7)

Architecture hexagonale (domain / application / infrastructure / interfaces).

**Domaine :**
- `User` — agrégat racine (id UUID, username, displayName)
- `RefreshToken` — token opaque haché SHA-256, révocable, TTL 7 jours
- `HitlRequest` — demande d'approbation (PENDING → APPROVED / REJECTED, expiration 15 min)

**API REST (`/api/*`) :**

| Méthode | Endpoint | Auth | Description |
|---|---|---|---|
| `GET` | `/api/auth/csrf` | public | Génère le cookie XSRF-TOKEN, retourne le token XOR-encodé |
| `GET` | `/api/auth/token` | session | Échange la session WebAuthn contre JWT + refresh token |
| `POST` | `/api/auth/refresh` | public | Rotation du refresh token → nouveau JWT |
| `GET` | `/api/agents` | JWT | Liste des agents |
| `GET` | `/api/hitl` | JWT | File HITL |
| `POST` | `/api/hitl/requests` | public (NetworkPolicy) | Soumission demande HITL depuis le gateway |
| `GET` | `/api/hitl/requests/{id}` | public (NetworkPolicy) | Poll statut HITL depuis le gateway |
| `GET` | `/api/hitl` | JWT | Liste des demandes HITL en attente (console) |
| `POST` | `/api/hitl/{id}/approve` | JWT | Approbation |
| `POST` | `/api/hitl/{id}/reject` | JWT | Rejet |
| `GET` | `/actuator/health` | public | Healthcheck Kubernetes |

**Endpoints Spring Security natifs (sans préfixe `/api`) :**

| Méthode | Endpoint | Description |
|---|---|---|
| `GET` | `/admin/setup` | Page form-login Spring Security (bootstrap) |
| `POST` | `/admin/setup` | Traitement du formulaire (credentials admin) |
| `GET` | `/webauthn/register` | Page d'enregistrement passkey générée par Spring |
| `POST` | `/webauthn/register/options` | Challenge d'enregistrement |
| `POST` | `/webauthn/register` | Soumission du credential |
| `POST` | `/webauthn/authenticate/options` | Challenge d'authentification |
| `POST` | `/login/webauthn` | Vérification du credential → session |

**Base de données :**

Migrations Flyway dans `src/main/resources/db/migration/` :

| Version | Fichier | Contenu |
|---|---|---|
| V1 | `V1__users_and_webauthn.sql` | Tables `users`, `refresh_tokens`, `hitl_requests` |
| V4 | `V4__spring_webauthn_schema.sql` | Tables `user_entities`, `user_credentials` (noms hardcodés Spring Security) |
| V5 | `V5__webauthn_id_to_text.sql` | Migration colonnes id/FK de `BYTEA` → `TEXT` |

---

## Flow d'authentification passkey (bout en bout)

### Bootstrap (une seule fois — admin)

```
navigateur → GET /admin/setup
           → Spring Security form login (page HTML générée)
POST /admin/setup (admin / changeme-phase0)
           → session créée, redirect 302 vers /webauthn/register
GET /webauthn/register
           → page HTML Spring Security avec challenge + CSRF XOR-encodé
[Bouton Register] → POST /webauthn/register/options → POST /webauthn/register
           → credential sauvé dans user_credentials (PostgreSQL)
```

### Login quotidien (passkey → JWT)

```
React /login
  1. GET /api/auth/csrf          → pose XSRF-TOKEN cookie, retourne token XOR-encodé
  2. GET /api/auth/token         → 401 (pas de session) → on continue
  3. POST /webauthn/authenticate/options  (header X-XSRF-TOKEN: <xor-token>)
                                 → challenge JSON
  4. navigator.credentials.get() → signature (browser + authenticator)
  5. POST /login/webauthn        → Spring Security vérifie signature → session JSESSIONID
  6. GET /api/auth/token         → échange session → { accessToken, refreshToken }
  7. saveTokens() → sessionStorage + localStorage
  8. navigate({ to: "/" })
```

---

## Problèmes techniques résolus (Spring Security 7 + PostgreSQL)

### 1. `BearerTokenAuthenticationEntryPoint` interceptait `/login`

**Symptôme :** `GET /login` → 401 avec `WWW-Authenticate: Bearer`

**Cause :** `oauth2ResourceServer()` enregistre une `AuthenticationEntryPoint` qui intercepte
toutes les requêtes non-authentifiées, y compris `/login`, dans la même filter chain.

**Fix :** Deux filter chains avec `@Order` :
- Chain 1 (order 1) : `.securityMatcher("/admin/setup", "/logout")` — form login seul, pas de JWT
- Chain 2 (order 2) : tout le reste — WebAuthn + JWT resource server

### 2. `AntPathRequestMatcher` supprimé en Spring Security 7

**Symptôme :** Erreur de compilation — classe introuvable

**Fix :** Remplacé par lambdas : `request -> request.getServletPath().startsWith("/api/")`

### 3. Redirect `/login;jsessionid=...` et port manquant

**Symptôme :** Spring redirige vers `http://localhost/login;jsessionid=xxx` (sans port, avec jsessionid dans l'URL)

**Causes :**
- Tomcat ajoute jsessionid dans l'URL si `tracking-modes` non configuré
- nginx transmet `Host: localhost` (sans port) au lieu de `Host: localhost:8888`

**Fix :**
```yaml
# application.yml
server:
  forward-headers-strategy: framework
  servlet:
    session:
      tracking-modes: cookie
```
```nginx
proxy_set_header Host $http_host;          # conserve le port
proxy_set_header X-Forwarded-Host $http_host;
proxy_set_header X-Forwarded-Proto $scheme;
```

### 4. NPE : `csrfToken is null` sur `/webauthn/register`

**Symptôme :** 500 — `DefaultWebAuthnRegistrationPageGeneratingFilter` appelle `csrfToken.getHeaderName()`

**Cause :** CSRF désactivé dans la filter chain qui couvre `/webauthn/register`

**Fix :** CSRF réactivé avec `CookieCsrfTokenRepository.withHttpOnlyFalse()`, paths `/api/**` exclus
(ils utilisent Bearer JWT)

### 5. `operator does not exist: bytea = character varying`

**Symptôme :** 500 sur `POST /webauthn/register/options`

**Cause :** Spring Security's `Bytes` est passé via `setObject()` → le driver PostgreSQL JDBC appelle
`Bytes.toString()` → base64url string → `character varying`. Les colonnes id/FK étaient `BYTEA`.
Vérifié en décompilant `JdbcPublicKeyCredentialUserEntityRepository.class`.

**Fix :** Migration V5 — colonnes `id`, `credential_id`, `user_entity_user_id` passées de `BYTEA` à `TEXT`.
Colonnes blob (`public_key`, `attestation_object`, etc.) conservées en `BYTEA` (elles, utilisent `setBytes()`).

### 6. `/login/webauthn.js` servi comme React SPA

**Symptôme :** `setupRegistration` undefined dans la console ; aucune requête réseau au clic Register

**Cause :** nginx `location = /login` (exact match) ne couvre pas `/login/webauthn.js` → `try_files`
renvoie `index.html`

**Fix :** Ajout de `location /login/` (prefix match) proxiant vers le backend Spring Security

### 7. React Router intercepte `/login` avant nginx

**Symptôme :** Navigation SPA vers `/login` → page React Spring-like disparaît, reload → Spring Security

**Cause :** `createRoute({ path: "/login" })` dans TanStack Router intercepte la navigation client-side.
Nginx ne reçoit `/login` que lors d'un rechargement complet.

**Fix :** Séparation des responsabilités :
- `/login` → React SPA (nginx : `try_files /index.html`)
- `/admin/setup` → Spring Security (nginx : proxy vers backend)
- Spring Security `loginPage("/admin/setup")` + `loginProcessingUrl("/admin/setup")`

### 8. `XSRF-TOKEN` cookie non initialisé / token XOR-encodé

**Symptôme :** `POST /webauthn/authenticate/options` → 403 CSRF rejected

**Cause :** Spring Security 7 utilise `XorCsrfTokenRequestAttributeHandler` — le cookie contient le
UUID brut, mais le header `X-XSRF-TOKEN` doit contenir la valeur XOR-encodée (différente à chaque
appel). Le cookie ne doit pas être lu directement.

**Fix :** Endpoint `GET /api/auth/csrf` qui injecte `CsrfToken` (Spring le résout et pose le cookie)
et retourne `csrfToken.getToken()` — la valeur XOR-encodée correcte pour le header.

---

## Compléments Sprint 5 — HITL gateway + Langfuse tracing

### Intégration HITL gateway ↔ console

Le MCP Gateway soumet les appels sensibles (`hitlRequired: true`) à la console sans JWT — le chemin
est protégé par Kubernetes NetworkPolicy (seul le namespace `agents` peut atteindre `platform`).

```
gateway → POST /api/hitl/requests  (agentNamespace, agentServiceAccount, toolName, argumentsJson)
        ← { id }
gateway → GET  /api/hitl/requests/{id}   (poll toutes les 3 s, timeout 14 min)
        ← { status: PENDING | APPROVED | REJECTED | EXPIRED, decidedBy, decidedAt }
```

`SecurityConfig` : `permitAll()` sur ces deux endpoints seulement — le reste de `/api/**` exige un JWT.

`HitlController` : injection de `FindHitlRequestByIdUseCase` pour le poll (évite un `stream().filter()` sur la liste complète).

### Langfuse tracing

Chaque `tools/call` produit une trace Langfuse avec des spans imbriqués :

| Span | Champs `output` |
|---|---|
| `opa-check` | `allowed` |
| `hitl-wait` | `approved`, `decidedBy`, `decidedAt`, `waitMs` |
| `secret-injection` | `injected` (nom du paramètre) |
| `upstream-call` | texte de la réponse ou `error` |

`decidedBy` et `decidedAt` proviennent de la réponse de poll — ils permettent d'auditer qui a approuvé quel appel et à quelle heure, directement depuis Langfuse.

### Corrections flow d'authentification

**Logout incomplet** : le bouton « déconnexion » effaçait uniquement les tokens côté client. La session Spring (`JSESSIONID`) restait active → le prochain clic « se connecter avec un passkey » réutilisait la session sans déclencher `navigator.credentials.get()`. Fix : `handleLogout()` appelle d'abord `POST /logout` côté serveur.

**Court-circuit passkey** : `auth.ts` appelait `GET /api/auth/token` en début de flow et retournait directement si la session était encore valide. Supprimé — le flow passkey complet est toujours exécuté.

**TTL JWT** : allongé de 15 min à 1 h pour éviter les 401 silencieux dans la file HITL quand l'opérateur tarde à répondre.

---

## État de la roadmap Phase 0

| Sprint | Livrable | Statut |
|---|---|---|
| S1 | Cluster k3d, NetworkPolicies zero-trust, OpenBao, secret PostgreSQL dynamique | ✅ Terminé |
| S2 | LiteLLM, Gemini Flash + Ollama, demo bout-en-bout | ✅ Terminé |
| S3 | OPA policy bloquante, Langfuse auto-hébergé, agent Python tracé | ✅ Terminé |
| S4 | MCP Gateway (firewall outils, injection secrets, audit), Mock MCP Server | ✅ Terminé |
| S5 | Console React + Spring Boot, passkey WebAuthn, HITL end-to-end, Langfuse tracing | ✅ Terminé |
| S6 | Démo bout-en-bout filmée, documentation Phase 0 finalisée, orientation Phase 1 | ⏳ À venir |

---

## Sécurité Phase 0 — rappels

- Le mot de passe `changeme-phase0` est intentionnel en Phase 0. Il protège uniquement l'accès
  bootstrap (enregistrement du premier passkey). Une fois un passkey enregistré, ce chemin
  (`/admin/setup`) n'est plus nécessaire.
- La clé JWT est générée en mémoire au démarrage (`KeyPairGenerator.getInstance("RSA")`).
  Toutes les sessions sont invalidées au redémarrage du pod — acceptable en Phase 0.
- `GEMINI_API_KEY` n'est jamais dans le repo — toujours via `GEMINI_API_KEY=xxx task deploy:litellm:secret`.
