# ADR-003: Échange session WebAuthn → JWT applicatif via GET /api/auth/token

> Version anglaise : [ADR-003-webauthn-session-to-jwt-exchange.en.md](ADR-003-webauthn-session-to-jwt-exchange.en.md).

## Status
Accepted

## Date
2026-05-29

## Context
Spring Security 7 WebAuthn (`POST /login/webauthn`) produit une **session HTTP** (cookie
`JSESSIONID`) après vérification du passkey. La réponse JSON retourne `{ redirectUrl, authenticated }`,
pas de token JWT.

La console React utilise des **JWT Bearer** pour toutes ses requêtes API — architecture stateless
adaptée à Kubernetes (pas d'état de session partagé entre pods).

Ces deux modèles sont incompatibles sans couche de transition.

De plus, le CSRF de Spring Security 7 utilise `XorCsrfTokenRequestAttributeHandler` :
- Le cookie `XSRF-TOKEN` contient le UUID brut
- Le header `X-XSRF-TOKEN` doit contenir la valeur **XOR-encodée** (différente à chaque appel)
- Le cookie ne peut pas être lu directement par le JS pour construire le header

## Decision

Deux endpoints dédiés dans `TokenController` :

**1. `GET /api/auth/csrf`** — initialise le CSRF et retourne le token encodé

```java
@GetMapping("/csrf")
public ResponseEntity<CsrfResponse> csrf(CsrfToken csrfToken) {
    return ResponseEntity.ok(new CsrfResponse(csrfToken.getToken()));
}
```

Spring injecte `CsrfToken`, ce qui force la génération du token et la pose du cookie. La valeur
retournée est déjà XOR-encodée — c'est exactement ce que le header `X-XSRF-TOKEN` doit contenir.

**2. `GET /api/auth/token`** — échange la session contre JWT + refresh token

```java
@GetMapping("/token")
public ResponseEntity<TokenResponse> token(Authentication authentication) {
    if (authentication == null || !authentication.isAuthenticated()
            || authentication instanceof AnonymousAuthenticationToken) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    // émet JWT + refresh token, retourne { accessToken, refreshToken }
}
```

**Flow complet côté React :**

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

### Endpoint `POST /login/webauthn` custom qui retourne directement un JWT
- Pros : un seul aller-retour après la vérification du passkey
- Cons : nécessiterait de remplacer `WebAuthnLoginAuthenticationFilter` de Spring Security,
  ou de le chaîner avec un handler custom — API non publique, fragile
- Rejeté : trop de couplage avec l'implémentation interne Spring Security

### SessionStrategy personnalisée qui stocke le JWT dans la session
- Pros : transparent pour Spring Security
- Cons : mélange deux paradigmes (session + JWT) dans la même couche ; complexe à tester
- Rejeté : over-engineering

### Rester en session pure (pas de JWT)
- Pros : plus simple, pas de refresh token à gérer
- Cons : état de session partagé entre pods Kubernetes = besoin d'un session store Redis ;
  la session Spring Security est une dépendance opérationnelle lourde pour une Phase 0
- Rejeté : incompatible avec l'architecture stateless visée en Phase 1

### Lire la valeur brute du cookie XSRF-TOKEN pour construire le header
- Cons : Spring Security 7 valide la valeur XOR (masquage BREACH) — la valeur brute du cookie
  échoue la validation même si elle représente le même UUID
- Rejeté : ne fonctionne pas

## Consequences
- La session Spring Security est éphémère : créée par WebAuthn, consommée par `/api/auth/token`,
  puis plus utilisée
- La clé JWT est générée en mémoire au démarrage — toutes les sessions sont invalidées au
  redémarrage du pod (acceptable en Phase 0, à adresser en Phase 1 avec un secret Kubernetes)
- Le refresh token est stocké haché SHA-256 en base de données avec rotation à chaque usage
- `/api/auth/csrf` est accessible sans authentification (il initialise le processus de login)
- `/api/auth/token` retourne 401 si pas de session — c'est le signal normal que le login WebAuthn
  n'a pas encore été complété
