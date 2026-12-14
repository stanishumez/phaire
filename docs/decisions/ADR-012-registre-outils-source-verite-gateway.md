# ADR-012 : Registre d'outils de la console, source de vérité du MCP Gateway

> Version anglaise : [ADR-012-registre-outils-source-verite-gateway.en.md](ADR-012-registre-outils-source-verite-gateway.en.md).

## Statut
Proposé

## Date
2026-11-21

## Contexte

La console expose un registre d'outils (`/api/tools`, table `tools`, Flyway V7) avec statut activé/désactivé, HITL par défaut, catégorie, niveau de risque et schéma d'entrée. Le kill switch (ADR-010) désactive tous les outils activés. Le document produit (§5.3, §11.4, §11.8) annonce que la désactivation d'un outil prend effet immédiatement, sans redémarrage.

Le MCP Gateway ne consulte pas ce registre :

- sa liste d'outils (nom, schéma, upstream, injection de secret, `hitlRequired`) provient de `/etc/gateway/config.json`, lu une fois au démarrage (`gateway/src/config.ts`) ;
- `GET /api/agents/resolve/{technicalId}` renvoie `allowedTools` sans filtrer les outils désactivés ;
- le déclenchement HITL dépend de `hitlRequired` dans le fichier, pas de `hitlByDefault` ni de « forcer HITL » côté console, ni d'OPA.

Conséquences : désactiver un outil, forcer le HITL ou déclencher le kill switch côté outils n'a **aucun effet** sur le gateway. Le kill switch ne bloque les appels que par la suspension des agents. Le SDD (`sdd-mcp-gateway-console.md` §2) prévoit en outre qu'OPA décide `requireHitl`, alors qu'il ne renvoie aujourd'hui qu'un booléen.

Par ailleurs, `tools/list` interroge OPA une fois par outil, en série, et chaque `tools/call` ouvre une nouvelle connexion upstream.

## Décision

### 1. Le registre console devient la source de vérité

Nouvel endpoint `GET /api/gateway/tool-registry`, appelé par le gateway sans JWT, avec le même niveau de protection que `/api/agents/resolve/**` (ADR-006). Il est en plus bloqué sur le nginx public de la console (`location ^~ /api/gateway/ { return 404; }`). Il renvoie **les seuls outils activés et routables** (URL upstream renseignée ; si `requiresSecret`, emplacement OpenBao complet) :

```json
{
  "version": "<hash du contenu>",
  "tools": [
    {
      "name": "crm__read_contact",
      "mcpServer": "crm",
      "upstreamUrl": "http://crm-mcp.tools.svc:8080/mcp",
      "description": "…",
      "category": "read",
      "riskLevel": "low",
      "hitlByDefault": false,
      "inputSchema": { },
      "secretInjection": { "vaultPath": "secret/data/crm", "vaultKey": "token", "paramName": "apiKey" }
    }
  ]
}
```

- Support de `ETag` / `If-None-Match` (304 si inchangé).
- Le registre porte l'URL upstream et la configuration d'injection de secret (chemin OpenBao, clé dans le secret KV, nom du paramètre injecté). Ce ne sont pas des secrets ; le secret reste dans OpenBao et n'est lu que par le gateway au moment de l'appel. Migration Flyway V11 : colonnes `upstream_url`, `secret_vault_path`, `secret_vault_key`, `secret_param_name` sur `tools`. La règle `requiresSecret` ⇒ emplacement complet est validée dans le domaine à la création et à la modification (pas de contrainte SQL, pour ne pas bloquer la migration des lignes existantes).
- Un outil absent de la réponse (désactivé ou supprimé) est refusé par le gateway, quel que soit `allowedTools`.

### 2. Rafraîchissement et repli

| Paramètre | Valeur | Variable |
|---|---|---|
| Intervalle de rafraîchissement | 5 s | `TOOL_REGISTRY_REFRESH_SECONDS` |
| Durée maximale d'usage du dernier instantané si la console est injoignable | **60 s** depuis le dernier rafraîchissement réussi | `TOOL_REGISTRY_MAX_STALENESS_SECONDS` |

- Le gateway rafraîchit en tâche de fond ; les requêtes lisent l'instantané en mémoire.
- Console injoignable : le dernier instantané reste utilisé jusqu'à 60 s ; au-delà, `tools/list` renvoie une liste vide et `tools/call` est refusé avec une erreur explicite (fail closed). Log `ERROR` et span Langfuse `registry-stale`.
- Démarrage sans instantané : aucun outil exposé tant que le premier chargement n'a pas réussi ; `/health` reste `ok`, `/ready` répond 503.
- Délai d'effet d'une désactivation, d'un « forcer HITL » ou du kill switch : **≤ 5 s** en fonctionnement nominal.
- Readiness probe sur `/ready` : un gateway au registre périmé sort du Service. Liveness reste sur `/health`.
- La résolution d'agent reste faite à chaque requête (inchangée). Si elle venait à être mise en cache, la même borne de 60 s s'appliquerait.
- Mode développement local sans `consoleUrl` : `config.tools` reste lu comme repli, sur le modèle du `legacy_allowlist` Rego. Ce mode n'est pas supporté en Phase 1.

### 3. OPA renvoie une décision structurée

Le gateway transmet à OPA le contexte de l'outil issu du registre (`tool_category`, `tool_risk_level`, `hitl_by_default`, `mcp_server`) en plus du contexte agent. Deux règles :

- `data.phaire.mcp.decision` → `{ "allow": bool, "require_hitl": bool, "reasons": [string] }`, utilisée par `tools/call`. Le HITL est déclenché si `require_hitl` est vrai ; la valeur par défaut reproduit le comportement actuel (`require_hitl` = `hitl_by_default`). Les `reasons` alimentent la « justification OPA » affichée dans la demande HITL.
- `data.phaire.mcp.visible_tools` → ensemble des noms d'outils autorisés, à partir de la liste du registre passée en `input.tools`. Utilisée par `tools/list` : **une seule requête OPA** au lieu d'une par outil.

`data.phaire.mcp.allow` est conservée pendant la transition.

### 4. Connexions upstream réutilisées

Un client MCP par upstream, gardé ouvert et réutilisé ; en cas d'échec, la connexion est jetée et l'appel suivant reconnecte. Pas de nouvel essai automatique : un outil d'écriture pourrait s'exécuter deux fois. Timeout par appel : défaut du SDK MCP (60 s). Les clients des upstreams disparus du registre sont fermés au rafraîchissement suivant.

## Alternatives considérées

### Push console → gateway (webhook ou SSE)
- Pro : propagation quasi instantanée
- Con : canal console → gateway à ouvrir et à protéger, gestion des replicas et des événements manqués, rattrapage nécessaire de toute façon
- Rejeté : le polling à 5 s couvre le besoin et reste simple. À reconsidérer si un délai sub-seconde est exigé.

### Lecture du registre à chaque requête, sans cache
- Pro : aucune donnée périmée
- Con : un aller-retour console supplémentaire par `tools/list` et `tools/call`, couplage fort de la latence
- Rejeté.

### Publier le registre dans les données OPA (`PUT /v1/data/...`)
- Pro : réutilise le push console → OPA de l'éditeur de politiques
- Con : ce push est best-effort (la sauvegarde DB réussit même si OPA est injoignable), divergence silencieuse possible ; l'URL upstream et la configuration de secret ne relèvent pas de la politique
- Rejeté.

### Repli illimité sur le dernier instantané
- Pro : disponibilité maximale
- Con : fail open — un outil désactivé pendant une panne console resterait utilisable indéfiniment
- Rejeté au profit de la borne de 60 s.

### Filtrer `allowedTools` côté `/resolve` uniquement
- Pro : correctif minimal pour la désactivation
- Con : ne transporte ni le HITL forcé, ni l'upstream, ni la configuration de secret ; le fichier de configuration reste nécessaire
- Rejeté.

## Conséquences

- `config.json` du gateway ne contient plus que l'infrastructure (`opaUrl`, `openBaoUrl`, `consoleUrl`) ; la ConfigMap des outils disparaît en Phase 1.
- La désactivation d'un outil et le kill switch deviennent effectifs côté gateway sous 5 s ; les specs produit sont amendées (« immédiatement » → « sous 5 secondes »).
- Une panne console de plus de 60 s bloque tous les appels d'outils. C'est déjà le cas en pratique, la résolution d'agent échouant à chaque requête.
- Les appels déjà en cours (y compris en attente HITL) ne sont pas interrompus par une désactivation ; le contrôle s'applique à la décision suivante.
- Une NetworkPolicy ne filtre pas par chemin HTTP : `/api/gateway/**` a la même exposition interne que `/api/agents/resolve/**`. Or `allow-ingress-from-agents` (namespace `platform`) laisse aujourd'hui les pods agents joindre tous les pods `platform`, dont `console-backend` et les serveurs MCP upstream. Le registre ne contient aucun secret, mais il révèle les URL upstream. Corrigé le 2026-11-24 (amendement ADR-006) : depuis `agents`, seuls `mcp-gateway`, `litellm` et `openbao` sont joignables, et le backend refuse les endpoints internes arrivant par le nginx public.
- `mcp-allowlist.rego` expose `decision` et `visible_tools` (tests `policies/mcp-allowlist_test.rego`). La même politique est reportée dans les ConfigMaps OPA et, via V11, dans la politique pré-seedée en base, uniquement si elle n'a jamais été éditée depuis la console (`updated_by = 'system'`).
- Ordre de déploiement : OPA, puis console (V11), puis gateway. Un gateway face à une politique OPA sans `decision` refuse tout (fail closed).
- La découverte automatique des outils auprès des serveurs MCP (pré-remplissage du registre depuis `tools/list` upstream) est hors périmètre de cet ADR et sera traitée séparément.
- Références : ADR-006 (endpoints internes permitAll + NetworkPolicy), ADR-010 (kill switch), `docs/etude-mcphub.md` (option C).
