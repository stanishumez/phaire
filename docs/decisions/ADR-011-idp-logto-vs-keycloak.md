# ADR-011 : Fournisseur d'identité — Logto (vs Keycloak)

> Version anglaise : [ADR-011-idp-logto-vs-keycloak.en.md](ADR-011-idp-logto-vs-keycloak.en.md).

## Statut
Proposé (cible Phase 2 — non implémenté en Phase 1)

## Date
2026-06-29

## Contexte

En Phase 1, deux mécanismes d'identité coexistent, traités séparément :

- **Authentification humaine** de la console : passkeys (WebAuthn) en premier facteur, sessions échangées contre un JWT RS256 (cf. ADR-003). Pas de SSO d'entreprise.
- **Identité machine des agents** : les agents k8s sont résolus depuis leur ServiceAccount Kubernetes (`GET /api/agents/resolve/{technicalId}`, cf. ADR-006), les agents n8n via un jeton de service UUID statique (`GET /api/agents/resolve-token/{uuid}`, cf. ADR-009).

La Phase 2 introduit deux exigences nouvelles, identifiées comme hors périmètre Phase 1 (cf. document produit §14.2, architecture §10.4) :

1. **SSO OIDC** pour fédérer l'authentification de la console vers les annuaires d'entreprise du client (Entra ID, Google Workspace, Okta, ou tout IdP OIDC/SAML), en complément des passkeys.
2. **Unification de l'identité machine (M2M)** des agents non résidents du cluster (n8n, agents tiers, scripts externes), aujourd'hui sur jetons statiques, vers un standard OAuth 2.1 — jetons scopés, expirables, vérifiables par l'OPA.

Contraintes structurantes :
- **Souveraineté** : l'IdP doit être open source et auto-hébergeable sur le cluster k3s OVH (pas de dépendance à un SaaS d'identité non-européen dans le chemin nominal).
- **Standards** : OIDC / OAuth 2.1 côté humain et côté machine, pour rester interopérable avec le resource server Spring Security 7 déjà en place et avec l'OPA.
- **Multi-tenant** : compatible avec la décision Phase 2 single-tenant → multi-tenant (architecture §2.5).
- **Non-substitution** : l'IdP établit *qui* est l'appelant ; il ne remplace ni l'OPA (politique fine, *quoi*), ni OpenBao (secrets).

Deux candidats ont été évalués : **Logto** et **Keycloak**.

## Décision

**Logto** est retenu comme fournisseur d'identité cible de la Phase 2, auto-hébergé sur le cluster. **Keycloak** est conservé comme alternative de repli : les deux parlant OIDC/OAuth, le coût de bascule reste faible si Logto se révèle inadapté en mission.

Périmètre de la décision :
- Logto assure le **SSO humain** de la console (OIDC), en complément — non en remplacement — des passkeys WebAuthn.
- Logto émet les **identités machine M2M** (flux *client credentials*) des agents **non-Kubernetes** uniquement.
- Les agents **résidant dans le cluster** conservent la trajectoire ServiceAccount → SPIFFE/SPIRE (architecture §5.2), mieux alignée sur l'identité workload cryptographique que le couple `client_id`/`client_secret`. Ils ne sont pas migrés vers `client_credentials`.

## Alternatives considérées

### Logto
- Pros :
  - **M2M first-class** : les applications machine-to-machine (`client_id`/`client_secret`, flux *client credentials* avec `resource` + `scope`) sont un concept de premier ordre, directement exploitable pour l'identité des agents non-k8s.
  - **Multi-tenant first-class** : *organizations* + *organization tokens* se mappent un-pour-un sur l'isolation par tenant visée en Phase 2.
  - OAuth 2.1, OIDC et SAML ; connecteurs SSO d'entreprise préconstruits (Entra ID, Google Workspace, Okta) + OIDC/SAML custom.
  - DX moderne, API REST claire, configuration légère.
  - Open source, auto-hébergeable (PostgreSQL) → compatible souveraineté.
- Cons :
  - Projet plus jeune que Keycloak ; track-record « grand compte / secteur régulé » moins établi.
  - Autorisation fine moins riche que les Authorization Services / UMA de Keycloak — non bloquant, l'autorisation fine restant du ressort de l'OPA.
- Retenu

### Keycloak
- Pros :
  - Très mature, éprouvé en environnement régulé — argument de crédibilité face à un RSSI.
  - Autorisation fine native (Authorization Services, UMA), large couverture protocolaire, écosystème étendu.
  - Modèle *service accounts* / `client_credentials` également disponible pour le M2M.
  - Open source, auto-hébergeable → compatible souveraineté.
- Cons :
  - Plus lourd à opérer (JVM, empreinte mémoire, configuration), DX plus austère.
  - M2M et multi-tenant possibles mais moins « premier ordre » que chez Logto (realms ≠ organizations légères).
- Rejeté comme cible, **conservé comme repli** : la conformité OIDC/OAuth des deux solutions rend la substitution peu coûteuse.

### Aucun IdP dédié (statu quo : passkeys + jetons maison)
- Pro : rien de nouveau à déployer ni à opérer.
- Con : pas de SSO d'entreprise (bloquant pour l'intégration client Phase 2) ; jetons statiques d'agents non standardisés, non expirables, difficiles à scoper et à auditer.
- Rejeté : ne couvre aucune des deux exigences Phase 2.

## Conséquences

- **Nouveau composant stateful** sur le cluster : Logto + son PostgreSQL dédié, à déployer, sauvegarder et sécuriser (NetworkPolicies, TLS).
- **Console** : le backend Spring Security 7 (déjà resource server JWT) ajoute un flux de connexion OIDC à côté du flux WebAuthn ; le routing de connexion devra arbitrer passkey vs SSO (extension de la logique d'ADR-004).
- **Agents non-k8s** : migration des jetons statiques (bearer n8n, UUID) vers des jetons OAuth M2M. La résolution d'agent côté gateway évolue pour valider un JWT (claims `sub`, `scope`, `aud`) plutôt qu'un jeton opaque ; l'OPA consomme ces claims.
- **Secret M2M** : le `client_secret` est un secret statique long-vécu — il doit être stocké dans OpenBao et rotationné, ce qui crée une tension assumée avec le principe « pas de secret statique » (atténuée pour les agents k8s, qui restent sur l'identité workload).
- **Multi-tenant** : les *organizations* Logto deviennent le support d'isolation des tenants si le scénario multi-tenant managé est ouvert (architecture §2.5).
- **Risque de dépendance upstream** : atténué par le caractère standard d'OIDC/OAuth et par Keycloak conservé en repli interchangeable.
- **Non implémenté en Phase 1** : décision activée à la première mission Phase 2 (architecture §15.3). À reclasser en `Accepted` lorsque le déploiement est engagé, ou à réviser si la mission impose l'IdP existant du client.

## Références
- Architecture : §5.2 (identité workload), §10.4 (fournisseur d'identité — brique candidate), §13.2 (authentification console), §15.3 (Phase 2).
- Produit Phase 1 : §14.2 (hors périmètre Phase 2).
- ADR liés : ADR-003 (échange session→JWT), ADR-004 (routing /login), ADR-006 (auth HITL permitAll + NetworkPolicy), ADR-009 (intégration n8n — jeton de service UUID).
