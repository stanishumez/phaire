# ADR-010 : Kill switch d'urgence — suspension globale agents + désactivation outils

> Version anglaise : [ADR-010-kill-switch-urgence-agents-outils.en.md](ADR-010-kill-switch-urgence-agents-outils.en.md).

## Statut
Accepted

## Date
2026-06-07

## Contexte

En environnement de production, un incident de sécurité (agent compromis, politique OPA défaillante, tool call malveillant) peut nécessiter un arrêt immédiat de tous les agents actifs et outils MCP. L'opérateur doit pouvoir déclencher cet arrêt en quelques secondes depuis la console, sans avoir à suspendre les agents un par un.

Exigences :
- Action atomique unique depuis la console React
- Double confirmation UI pour éviter les déclenchements accidentels
- JWT requis (action d'opérateur connecté, jamais anonymous)
- Réactivation intentionnellement manuelle — pas de "undo" automatique
- Feedback immédiat : nombre d'agents suspendus + outils désactivés

## Décision

**Backend** : `KillSwitchUseCase` transactionnel — `agentRepository.findAll()` → filtre `APPROVED | PRODUCTION` → `agent.suspend()` + `agentRepository.save()` ; `toolRepository.findAll()` → filtre `isEnabled()` → `tool.disable()` + `toolRepository.save()`. Retourne `{suspendedAgents, disabledTools}`.

**Endpoint** : `POST /api/admin/kill-switch` protégé par la filter chain JWT standard (`@Order(3)`). Pas de route dédiée dans le security config — la convention `hasRole("OPERATOR")` suffit.

**Frontend** : route `/kill-switch` avec affordance visuelle danger (rouge), deux étapes : bouton primaire → confirmation → appel API. Après succès, affiche les compteurs et message de guidage pour la réactivation manuelle.

**Nav** : entrée "Kill Switch" en rouge dans la sidebar (`text-red-500/70`, `hover:text-red-400`) pour la distinguer des entrées opérationnelles.

## Alternatives considérées

### NetworkPolicy "nuke" (couper le réseau agents)
- Pro : arrêt plus radical (coupe aussi les connexions en cours)
- Con : nécessite kubectl / accès k8s hors console ; hors de portée de l'opérateur non-infra
- Rejeté : la console doit être suffisante pour l'opérateur de garde

### Endpoint non authentifié sur NetworkPolicy interne
- Pro : accessible même si le JWT est compromis
- Con : surface d'attaque supplémentaire ; NetworkPolicy ne couvre pas ce cas aujourd'hui
- Rejeté : scope Phase 2 si le besoin émerge

### Undo / réactivation groupée
- Pro : rétablissement rapide après fausse alarme
- Con : risque de re-activation automatique d'agents réellement compromis ; l'opérateur doit vérifier chaque agent avant de le remettre en production
- Rejeté : réactivation manuelle obligatoire (agent par agent, page /agents et /tools)

## Conséquences

- `POST /api/admin/kill-switch` est idempotent : re-déclencher n'a pas d'effet si tous les agents sont déjà suspendus.
- Les agents `PROPOSED`, `SUSPENDED` et `ARCHIVED` ne sont pas touchés.
- Les outils déjà désactivés ne sont pas touchés.
- La réactivation se fait manuellement depuis `/agents` (bouton Approve/Promote) et `/tools` (toggle Enable).
- Un log `WARN` est émis avec les compteurs à chaque activation pour l'audit trail.
