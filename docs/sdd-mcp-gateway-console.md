# Phaire — Phase 1 Produit : MCP Gateway, Console & Agent Governance

## Objectif

Faire évoluer Phaire d’un MVP technique fonctionnel vers un premier produit démontrable centré sur la gouvernance des agents IA.

La priorité n’est plus d’ajouter de nouvelles briques d’infrastructure, mais de renforcer les composants propriétaires Netvolution :

1. MCP Gateway
2. Console d’administration
3. Catalogue des agents
4. Gouvernance des tools MCP
5. HITL opérationnel
6. Audit et observabilité lisibles par un DSI/RSSI

## Contexte existant

Le projet dispose déjà de :

- Kubernetes k3s sur OVH Public Cloud
- OpenBao pour les secrets
- LiteLLM comme LLM Gateway
- OPA comme moteur de policies
- Langfuse pour les traces
- MCP Gateway custom
- Console React + Spring Boot
- WebAuthn/Passkey opérationnel en Phase 0
- HITL end-to-end fonctionnel
- Déploiement Phase 1 avec ingress TLS

La stack open source doit rester intégrée, mais ne constitue pas le produit principal. Le produit principal est le control plane de gouvernance.

## Périmètre de cette phase

### 1. Agent Catalogue

Créer un vrai catalogue d’agents administrable depuis la console.

Chaque agent doit avoir au minimum :

- identifiant technique
- nom lisible
- description
- propriétaire métier
- propriétaire technique
- environnement : dev, staging, production
- statut : proposed, approved, production, suspended, archived
- niveau de risque : low, medium, high, critical
- classification AI Act : none, limited-risk, high-risk, prohibited
- mode de logs : full, pseudonymised, metadata-only
- durée de rétention des logs
- liste des tools MCP autorisés
- modèles LLM autorisés
- date de création
- date de dernière modification

Attendus :

- migrations Flyway backend
- entités JPA propres
- DTO typés
- endpoints REST sécurisés
- UI console : liste, détail, création, édition, suspension
- aucune utilisation de any côté TypeScript

### 2. MCP Gateway — Agent-aware governance

Faire évoluer le MCP Gateway pour qu’il ne raisonne plus seulement en tool call isolé, mais en fonction de l’agent appelant.

Le Gateway doit récupérer l’identité de l’agent à partir du contexte disponible :

- Kubernetes ServiceAccount
- JWT interne
- header interne signé si nécessaire

Le Gateway doit transmettre à OPA :

- agentId
- environment
- toolName
- toolServer
- action
- input metadata
- riskLevel
- aiActClassification
- user/context si disponible

OPA doit pouvoir décider :

- allow
- deny
- requireHitl
- requirePseudonymisation
- requireMetadataOnlyLogging

> **Amendement (ADR-012)** — Contrat OPA :
>
> - `data.phaire.mcp.decision` renvoie `{allow, require_hitl, reasons}` pour `tools/call`. Le HITL est déclenché par `require_hitl` (par défaut : `hitl_by_default` de l'outil), et non plus par la configuration du Gateway. Les `reasons` alimentent la justification OPA affichée dans la demande HITL.
> - `data.phaire.mcp.visible_tools` renvoie l'ensemble des outils autorisés pour `tools/list`, en une seule requête.
> - L'input OPA inclut le contexte outil issu du registre : `mcp_server`, `tool_category`, `tool_risk_level`, `hitl_by_default`.
> - `requirePseudonymisation` et `requireMetadataOnlyLogging` restent à spécifier.

### 3. Tool Registry

Créer un registre des tools MCP exposés.

Chaque tool doit avoir :

- nom technique
- serveur MCP source
- description
- catégorie : read, write, delete, external-call, admin, data-export
- niveau de risque
- nécessite secret : oui/non
- nécessite HITL par défaut : oui/non
- activé/désactivé
- schéma d’entrée si disponible
- schéma de sortie si disponible

La console doit permettre :

- afficher les tools disponibles
- voir leur niveau de risque
- voir quels agents peuvent les utiliser
- désactiver temporairement un tool
- forcer HITL sur un tool

> **Amendement (ADR-012)** — Le registre est la **source de vérité du Gateway** :
>
> - Champs supplémentaires par tool : URL upstream du serveur MCP, chemin OpenBao, clé du secret et nom du paramètre injecté (si `requiresSecret`). Ce ne sont pas des secrets.
> - Endpoint interne `GET /api/gateway/tool-registry` (sans JWT, modèle ADR-006, bloqué sur le nginx public) : outils activés et routables uniquement, avec `ETag`.
> - Le Gateway rafraîchit le registre toutes les 5 s. Console injoignable : dernier instantané utilisé au plus **60 s**, puis refus de tout appel (fail closed).
> - Un tool désactivé, un HITL forcé ou le kill switch prennent effet côté Gateway **sous 5 s**.
> - Le fichier `config.json` du Gateway ne contient plus de liste d'outils.
> - Évolution ultérieure, hors ADR-012 : découverte des tools auprès des serveurs MCP (`tools/list` upstream, pagination) pour pré-remplir le registre.

### 4. HITL amélioré

Le HITL existe déjà. Il faut le rendre exploitable comme fonctionnalité produit.

Chaque demande HITL doit afficher :

- agent
- tool appelé
- environnement
- niveau de risque
- justification OPA
- payload d’entrée filtré selon le mode de log
- date de demande
- expiration
- décision : approved, rejected, expired
- décideur
- commentaire de décision

UI attendue :

- liste des demandes en attente
- détail d’une demande
- bouton approve
- bouton reject
- champ commentaire
- historique des décisions
- filtre par agent, statut, niveau de risque

### 5. Policy Management minimal

Ne pas créer immédiatement un éditeur Rego complexe.

Créer une première abstraction lisible :

- Agent X peut utiliser tools A, B, C
- Tool Y nécessite HITL
- En production, les tools de catégorie delete nécessitent HITL
- Les agents high-risk utilisent metadata-only logging par défaut
- Les agents high-risk ne peuvent pas appeler de provider LLM non approuvé

Implémentation :

- conserver OPA/Rego comme source d’exécution
- ajouter dans la console une vue “Effective Policies”
- afficher les décisions récentes OPA
- ne pas permettre encore l’édition graphique complète des policies

### 6. Observability produit

Langfuse existe, mais la console doit fournir une vue métier simplifiée.

Créer dans la console :

- vue “Activity”
- derniers appels MCP
- appels autorisés
- appels bloqués
- appels avec HITL
- temps d’attente HITL
- erreurs upstream
- top agents par nombre d’appels
- top tools par nombre d’appels

Chaque événement doit permettre de remonter vers la trace Langfuse si disponible.

### 7. Sécurité

Contraintes obligatoires :

- aucun secret dans le frontend
- aucun secret dans Git
- injection de secrets uniquement côté serveur via OpenBao
- un agent ne voit jamais les secrets injectés
- les NetworkPolicies doivent continuer à bloquer les appels directs aux providers/outils
- les appels agents doivent passer par MCP Gateway et LiteLLM
- les endpoints internes Gateway → Console doivent rester protégés par NetworkPolicy ou mécanisme équivalent
- pas de permitAll exposé publiquement hors endpoints explicitement internes et isolés
- `/api/gateway/**` jamais exposé publiquement (bloqué sur le nginx de la console, ADR-012)
- le Gateway réutilise une connexion par serveur MCP upstream (reconnexion, timeout par appel) au lieu d'ouvrir une connexion par appel

### 8. Frontend

Stack existante :

- React 19
- TypeScript
- TanStack Router
- TanStack Query
- Vite

Contraintes :

- aucun any
- types explicites
- composants simples
- formulaires typés
- gestion claire loading/error/empty states
- UI orientée DSI/RSSI, pas développeur Kubernetes

Routes souhaitées :

- /dashboard
- /agents
- /agents/:id
- /tools
- /hitl
- /hitl/:id
- /activity
- /policies

### 9. Backend

Stack existante :

- Spring Boot 4
- Spring Security 7
- Java 21
- Gradle
- Flyway
- PostgreSQL

Contraintes :

- architecture hexagonale conservée
- séparation domain/application/infrastructure/interfaces
- endpoints REST propres
- DTO dédiés
- validation Bean Validation
- tests unitaires sur services métier
- tests WebMvc sur contrôleurs critiques
- migrations Flyway versionnées

### 10. Démonstration attendue

Créer un scénario de démo bout-en-bout :

1. Un agent “Sales Assistant” est enregistré dans le catalogue.
2. Il est autorisé à utiliser un tool CRM en lecture.
3. Il tente d’utiliser un tool admin ou delete.
4. OPA impose HITL.
5. La demande apparaît dans la console.
6. Un opérateur approuve ou rejette.
7. La décision est tracée.
8. L’activité est visible dans la console.
9. La trace détaillée reste disponible dans Langfuse.

### 11. Critères d’acceptation

La phase est terminée si :

- un agent peut être créé dans la console
- un tool MCP peut être affiché dans la console
- les droits agent/tool sont visibles
- le Gateway applique une décision dépendante de l’agent
- HITL affiche agent + tool + justification + décision
- l’activité récente est visible sans ouvrir Langfuse
- les traces Langfuse restent accessibles
- les policies OPA restent versionnées
- aucun secret n’est exposé
- le frontend compile sans any
- les tests backend critiques passent
- la démo bout-en-bout est reproductible

## Hors périmètre pour cette phase

Ne pas traiter maintenant :

- marketplace de connecteurs MCP
- éditeur graphique complet de policies
- multi-tenant complet
- billing client
- clustering Kubernetes avancé
- SSO entreprise complet sauf si déjà prévu séparément
- RAG avancé
- intégration CRM réelle Twenty
- support multi-organisation

## Priorité d’implémentation recommandée

1. Modèle Agent + migrations + API
2. UI Agent Catalogue
3. Modèle Tool Registry + API
4. Liaison Agent ↔ Tools
5. Enrichissement MCP Gateway avec agentId
6. Décisions OPA agent-aware
7. HITL enrichi
8. Démo bout-en-bout
9. Nettoyage documentation et README
10. Activity View (dépend de l’API Langfuse v2 — complexité à évaluer séparément)

## Résultat attendu

À la fin de cette phase, Phaire doit pouvoir être présenté comme :

Une console souveraine de gouvernance des agents IA permettant de déclarer les agents, contrôler leurs tools MCP, appliquer des policies, injecter les secrets côté serveur, imposer une validation humaine et tracer toutes les décisions sensibles.

Le produit ne doit pas être présenté comme un simple proxy MCP, mais comme un AI Governance Control Plane.
