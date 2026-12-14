# ADR-009 : Intégration n8n — authentification service token + identité agent par UUID

> Version anglaise : [ADR-009-n8n-integration-auth-service-token.en.md](ADR-009-n8n-integration-auth-service-token.en.md).

## Status

Accepted

## Date

Juin 2026

## Contexte

Le SDD-010 définit l'objectif : faire de n8n un runtime agentique gouverné par Phaire. Chaque workflow n8n doit être traité comme un agent enregistré dans le catalogue, avec application des politiques OPA, traçabilité Langfuse et HITL.

L'intégration nécessite de résoudre deux problèmes distincts qui n'ont pas de réponse évidente dans l'architecture existante :

### Problème 1 — Comment n8n s'authentifie-t-il auprès de la console backend ?

La console backend est protégée par WebAuthn + JWT utilisateur (Spring Security). Ce mécanisme est conçu pour des sessions humaines — il ne s'applique pas à un appel machine-to-machine depuis un package n8n.

Les endpoints consommés par les nodes n8n sont :
- `POST /api/n8n/agents` — enregistrement / mise à jour d'agent
- `GET /api/n8n/agents/{technicalId}` — contexte de gouvernance
- `POST /api/n8n/events` — événements métier pour l'audit trail

### Problème 2 — Comment le MCP Gateway identifie-t-il un agent n8n ?

Le gateway identifie actuellement les agents via leur **Kubernetes ServiceAccount JWT** (`system:serviceaccount:<namespace>:<name>`). Les workflows n8n n'ont pas de ServiceAccount k8s propre — ils s'exécutent dans le process n8n, pas dans un pod dédié.

## Decision

### Auth n8n → console backend : token statique `N8N_API_TOKEN`

Un bearer token statique est généré à l'installation (`openssl rand -hex 32`), stocké en k8s secret `n8n-api-token`, et injecté en variable d'environnement dans `console-backend`.

Une nouvelle Security filter chain Spring Security (`@Order(1)`) intercepte exclusivement `/api/n8n/**` et valide ce token via `N8nTokenAuthFilter`. En cas de succès, elle attribue `ROLE_N8N` au contexte de sécurité. Les chains WebAuthn/JWT existantes (`@Order(2)` et `@Order(3)`) ne sont pas modifiées.

```java
// Chain @Order(1) — n8n uniquement
http.securityMatcher("/api/n8n/**")
    .addFilterBefore(new N8nTokenAuthFilter(n8nApiToken), ...)
    .authorizeHttpRequests(auth -> auth.anyRequest().hasRole("N8N"));
```

### Identité agent pour Tool Call : service token UUID

Le node `Register Agent` crée l'agent dans le catalogue et retourne un **service token** (UUID v4 stocké dans la colonne `service_token` de la table `agents`). L'enregistrement est idempotent — exécutions successives du même workflow retournent toujours le même token.

Le node `Tool Call` utilise ce service token comme `Authorization: Bearer <uuid>` vers le MCP Gateway.

Le gateway détecte le format UUID (regex `^[0-9a-f]{8}-[0-9a-f]{4}-...`) et appelle `GET /api/agents/resolve-token/{uuid}` (endpoint `permitAll`, protégé par NetworkPolicy). Il obtient le contexte complet de l'agent (agentId, allowedTools, environment, riskLevel) et procède normalement avec OPA.

```
n8n workflow
  → Register Agent → serviceToken (UUID)
  → Tool Call (Bearer <uuid>) → MCP Gateway
    → GET /api/agents/resolve-token/{uuid} → console-backend
    → OPA check (allowedTools, statut) → upstream MCP server
```

Les paths k8s JWT (ServiceAccount) et service token coexistent dans le gateway — `extractIdentity()` gère les JWT, `extractServiceToken()` gère les UUID :

```typescript
// Path A — k8s agents (JWT)
let identity = extractIdentity(authHeader);
// Path B — n8n agents (UUID service token)
if (!identity) identity = await enrichIdentityByServiceToken(token, consoleUrl);
```

## Alternatives Considerées

### Auth n8n → console — NetworkPolicy only (permitAll)

- Pros : zéro auth à implémenter, cohérent avec HITL (ADR-006)
- Cons : les endpoints n8n sont plus sensibles que HITL — `POST /api/n8n/agents` crée et modifie des agents dans le catalogue de gouvernance ; les laisser ouverts permettrait à n'importe quel pod du cluster de modifier le catalogue sans traçabilité
- Rejeté : le risque de modification non autorisée du catalogue est trop élevé même en contexte intra-cluster

### Auth n8n → console — OAuth2 client credentials

- Pros : standard M2M, interopérable avec des fournisseurs d'identité externes (Keycloak, Zitadel)
- Cons : nécessite d'ajouter un Authorization Server (composant supplémentaire) ou d'étendre Spring Security OAuth2 côté console — complexité non justifiée pour un seul consommateur machine en Phase 1
- Rejeté : reporté en Phase 2 si le nombre d'intégrateurs M2M augmente

### Identité agent — ServiceAccount k8s dédié à l'instance n8n

- Pros : cohérent avec l'architecture existante ; le gateway n'a pas besoin d'être modifié
- Cons : toute l'instance n8n partage une identité unique — impossible de distinguer les policies OPA entre workflows (un workflow critique et un workflow expérimental auraient les mêmes `allowedTools`) ; n8n n'est pas forcément dans le cluster
- Rejeté : granularité insuffisante

### Identité agent — JWT signé court-vécu (HMAC ou RSA)

- Pros : stateless côté console (pas de lookup DB pour valider) ; standard dans les architectures OAuth2
- Cons : le gateway doit connaître la clé de signature pour valider localement, ou déléguer la validation à la console — le premier nécessite un partage de secret, le second équivaut à un lookup DB ; la révocation est complexe (liste noire ou TTL court avec renouvellement)
- Rejeté : la complexité de gestion de clés n'apporte pas de valeur en Phase 1 ; un UUID avec lookup DB est plus simple et suffit à l'échelle actuelle

### LLM Completion — proxy via console backend (OPA check côté serveur)

- Pros : OPA valide les modèles autorisés côté serveur avant d'appeler LiteLLM ; traçabilité centralisée
- Cons : ajoute un hop supplémentaire et un endpoint proxy à maintenir dans la console ; LiteLLM supporte déjà des teams/budgets par projet qui peuvent remplir ce rôle
- Rejeté en Phase 1 : le node `LlmCompletion` appelle LiteLLM directement avec le master key. La validation des modèles est du ressort de la configuration LiteLLM (model groups, budgets). Reporté en Phase 2 avec les features LiteLLM team-based.

## Conséquences

- **Catalogue de gouvernance** : les agents n8n apparaissent dans la console exactement comme les agents k8s — même cycle de vie PROPOSED → APPROVED → PRODUCTION, même écran de gestion.

- **OPA** : la policy `mcp-allowlist.rego` s'applique à tous les agents (k8s et n8n) sans distinction — `allowedTools` est vérifié avant chaque Tool Call.

- **HITL** : les Tool Calls n8n qui atteignent un outil `hitlRequired: true` créent une demande d'approbation dans la file d'attente de la console. Le node `HitlRequest` poll toutes les 5 secondes. La décision de l'opérateur débloque ou rejette l'exécution n8n.

- **Service token rotation** : aucune UI de rotation n'est implémentée en Phase 1. Un `kubectl patch` ou un nouvel appel à `POST /api/n8n/agents` (qui appelle `ensureServiceToken()` — idempotent, ne regénère pas si le token existe déjà) ne suffit pas. La rotation nécessite une suppression + recréation d'agent, ou un endpoint dédié à ajouter en Phase 2.

- **LiteLLM** : le node `LlmCompletion` utilise le master key LiteLLM stocké dans la credential n8n. En Phase 2, remplacer par un virtual key LiteLLM par agent pour isoler les budgets et les logs.

- **Portabilité** : le package `n8n-nodes-phaire` est indépendant de l'infrastructure k8s — les URLs (console, gateway, LiteLLM) sont des paramètres de la credential n8n. Il peut fonctionner avec une instance n8n hors-cluster si les endpoints sont accessibles.
