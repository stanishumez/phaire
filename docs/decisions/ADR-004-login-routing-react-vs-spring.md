# ADR-004: Séparation du routing /login (React SPA) et /admin/setup (Spring Security)

> Version anglaise : [ADR-004-login-routing-react-vs-spring.en.md](ADR-004-login-routing-react-vs-spring.en.md).

## Status
Accepted

## Date
2026-05-29

## Context
nginx sert une React SPA avec `try_files $uri $uri/ /index.html` — toute URL inconnue retourne
`index.html`. TanStack Router gère `/login` côté client.

Spring Security a besoin d'une page de login HTML (form login) pour le bootstrap admin : saisie
des credentials `admin / changeme-phase0` puis redirect vers `/webauthn/register`.

La solution naïve — proxier `/login` vers Spring Security — crée un conflit :
- Rechargement complet → nginx proxie → page Spring Security ✓
- Navigation SPA → TanStack Router intercepte → composant React LoginPage ✗ (contexte Spring
  Security absent, pas de session, le flow bootstrap ne fonctionne pas)

Par ailleurs, Spring Security génère ses assets WebAuthn sous `/login/webauthn.js`,
`/login/webauthn.css`, etc. Une `location = /login` (exact match nginx) ne couvre pas ces
sous-chemins, provoquant leur remplacement par `index.html`.

## Decision

Séparer les responsabilités par chemin :

| Chemin | Responsable | nginx |
|--------|-------------|-------|
| `/login` | React SPA (TanStack Router) | `try_files /index.html =404` — exact match |
| `/admin/setup` | Spring Security form login | proxy → backend |
| `/login/` (prefix) | Spring Security assets | proxy → backend |
| `/webauthn/` (prefix) | Spring Security WebAuthn | proxy → backend |

Spring Security configuré avec :
```java
.formLogin(form -> form
    .loginPage("/admin/setup")
    .loginProcessingUrl("/admin/setup")
    .defaultSuccessUrl("/webauthn/register", true))
```

nginx :
```nginx
location = /login {
    try_files /index.html =404;   # exact match — empêche /login/ de déclencher un 301
}
location = /admin/setup {
    proxy_pass http://console-backend...;
}
location /login/ {
    proxy_pass http://console-backend...;  # webauthn.js, webauthn.css
}
```

Note : `location /login/` (avec slash) sans `location = /login` causerait un redirect 301
de `/login` → `/login/` par nginx. Le exact match `location = /login` court-circuite ce comportement.

## Alternatives Considered

### Proxier `/login` vers Spring Security, désactiver la route React
- Pros : une seule source de vérité pour `/login`
- Cons : TanStack Router génère `createRoute({ path: "/login" })` — ce composant ne peut pas
  être désactivé sans refactoriser le routeur ; la navigation SPA (`navigate({ to: "/login" })`)
  après logout chargerait le composant React au lieu de la page Spring Security
- Rejeté : la déconnexion post-login fonctionnerait en rechargement mais pas en navigation SPA

### Mettre la page de login bootstrap sur `/` avec détection d'état
- Pros : pas de confusion de routing
- Cons : complexifie la logique de la page d'accueil, mélange deux états (bootstrap vs usage normal)
- Rejeté : over-engineering

### Utiliser un sous-domaine ou un port séparé pour le bootstrap
- Pros : isolation complète
- Cons : complexité d'infrastructure disproportionnée pour une opération one-shot en Phase 0
- Rejeté : trop lourd

## Consequences
- `/admin/setup` est le chemin bookmark à mémoriser pour les opérations d'administration Spring
  Security (bootstrap initial, éventuel reset de passkeys en Phase 1)
- La déconnexion dans la SPA (`clearTokens()` + `navigate({ to: "/login" })`) charge bien le
  composant React LoginPage sans rechargement complet
- Les assets Spring Security WebAuthn (`/login/webauthn.js`) sont correctement servis via le
  bloc `location /login/` même si `/login` est géré par React
- À documenter dans le runbook : si le passkey est perdu, aller sur `/admin/setup`, pas `/login`
