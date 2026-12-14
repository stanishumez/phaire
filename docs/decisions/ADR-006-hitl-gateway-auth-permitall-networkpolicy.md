# ADR-006: Authentification HITL gateway→console — permitAll + NetworkPolicy Kubernetes

> Version anglaise : [ADR-006-hitl-gateway-auth-permitall-networkpolicy.en.md](ADR-006-hitl-gateway-auth-permitall-networkpolicy.en.md).

## Status
Accepted

## Date
2026-06-05

## Context
Le MCP Gateway doit soumettre des demandes d'approbation humaine à la console
(`POST /api/hitl/requests`) et interroger leur statut (`GET /api/hitl/requests/{id}`) en polling.

Le gateway s'exécute en tant que pod Kubernetes dans le namespace `platform`, sans identité utilisateur :
il n'a pas de credentials WebAuthn, pas de session HTTP, et le flow passkey ne s'applique pas à un
service machine-to-machine.

Deux contraintes structurelles s'appliquent :

1. **Le gateway est l'émetteur, pas le consommateur.** Les endpoints HITL sont un canal entrant pour
   le gateway — leur protéger par JWT console nécessiterait que le gateway dispose d'un JWT console,
   ce qui crée un problème de bootstrap (qui émet le JWT du gateway ?).

2. **La console n'a qu'un seul émetteur de JWT** (clé RSA en mémoire, régénérée au redémarrage).
   Ajouter un second trust domain (gateway) imposerait soit un émetteur dédié soit un secret partagé,
   augmentant significativement la surface d'attaque en Phase 0.

## Decision
Les deux endpoints consommés par le gateway sont déclarés `permitAll()` dans Spring Security :

```java
.requestMatchers(HttpMethod.POST, "/api/hitl/requests").permitAll()
.requestMatchers(HttpMethod.GET,  "/api/hitl/requests/*").permitAll()
```

La protection repose exclusivement sur les **Kubernetes NetworkPolicies** :

- Le namespace `agents` est `default-deny` pour les connexions entrantes.
- Seul le namespace `platform` est accessible depuis `agents`.
- Aucun pod hors-cluster ne peut atteindre `console-backend` (pas d'`Ingress` exposé).

Le reste de l'API console (`GET /api/hitl`, `PATCH /api/hitl/{id}/approve`, etc.) reste
intégralement protégé par JWT.

## Alternatives Considered

### JWT service-account pour le gateway
- Pros : défense en profondeur, traçabilité par token
- Cons : nécessite un émetteur JWT dédié (ou partager la clé RSA console), rotation des secrets,
  configuration supplémentaire dans le gateway — complexité non justifiée en Phase 0
- Rejeté : over-engineering pour un PoC intra-cluster

### API Key partagée (header `X-Gateway-Secret`)
- Pros : simple à implémenter, pas de JWT
- Cons : secret à stocker (OpenBao possible mais ajoute une dépendance de démarrage),
  à transmettre en clair dans les headers (TLS intra-cluster atténue mais n'élimine pas)
- Rejeté : NetworkPolicy offre une isolation équivalente sans gestion de secret supplémentaire

### mTLS entre gateway et console
- Pros : authentification mutuelle forte, standard cloud-native
- Cons : requiert un PKI ou un service mesh (Istio/Linkerd), sans valeur ajoutée en Phase 0 k3d
- Rejeté : Phase 1 (Kubernetes OVH) est le bon moment pour introduire un service mesh

## Consequences
- En Phase 0, la sécurité HITL repose sur l'isolation réseau Kubernetes, pas sur l'authentification
  applicative. C'est acceptable pour un PoC intra-cluster.
- **Phase 1 :** reconsidérer ce choix si le cluster est multi-tenant ou si la console est exposée
  par un Ingress. L'option recommandée sera alors un JWT service-account émis par le token controller
  Kubernetes (`ServiceAccountToken` via JWKS Kubernetes) ou un secret OpenBao.
- Les tests `@WebMvcTest` doivent vérifier que `POST /api/hitl/requests` retourne 200 sans
  authentification (regression guard contre un futur ajout involontaire de `authenticated()`).

## Amendement (2026-11-24) — exposition constatée en Phase 1

La console est exposée par Ingress (Traefik → nginx `console-frontend`), et ce nginx transmettait
tout `/api/` au backend : les endpoints `permitAll` (`POST /api/hitl/requests`,
`GET /api/hitl/requests/{id}`, `/api/agents/resolve/**`, `/api/agents/resolve-token/**`) étaient
joignables depuis Internet. Par ailleurs, la NetworkPolicy `allow-ingress-from-agents` laissait
les agents joindre tous les pods `platform`, y compris la console, OPA et les serveurs MCP upstream.

Corrections :
- **nginx** (`console/frontend/nginx.conf`) : 404 sur ces chemins et sur `/api/gateway/**` (ADR-012) ;
  `/api/hitl/requests` n'accepte que `GET` (liste console, JWT).
- **Backend** (`InternalEndpoints`) : en défense en profondeur, une requête vers ces endpoints portant
  l'en-tête `X-Real-IP` (posé par le nginx public) est refusée (`denyAll`), même si nginx la laissait passer.
- **NetworkPolicies** : depuis `agents`, seuls `mcp-gateway:3100`, `litellm:4000` et `openbao:8200`
  sont joignables (ingress côté `platform`, egress côté `agents`).

L'authentification applicative des appels gateway → console (JWT ServiceAccount ou mTLS) reste
la cible ; ces corrections ferment l'exposition sans la remplacer.
