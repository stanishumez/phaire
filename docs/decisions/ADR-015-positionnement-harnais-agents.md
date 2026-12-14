# ADR-015 : Positionnement face aux harnais d'agents — Phaire source de politique, harnais point d'application secondaire

> Version anglaise : [ADR-015-positionnement-harnais-agents.en.md](ADR-015-positionnement-harnais-agents.en.md).

## Statut
Proposé

## Date
2026-12-14

## Contexte

Les harnais d'agents (Claude Code, LangGraph, OpenAI Agents SDK, Spring AI, n8n…) intègrent de plus en plus de contrôles natifs : modes de permission, listes d'outils autorisés, hooks avant et après l'appel d'un outil, paramètres imposés par l'entreprise, demandes de confirmation à l'utilisateur. La spécification MCP intègre l'autorisation OAuth 2.1, et les passerelles MCP génériques se multiplient.

Une partie des fonctions de Phaire recouvre ces contrôles : liste d'outils par agent, HITL appel par appel, relais MCP. Si la valeur de Phaire reposait sur ces fonctions, elle diminuerait à chaque version des harnais. La question posée : **Phaire ne fait-il que compenser les faiblesses structurelles des harnais ?**

Test retenu : *si tous les harnais étaient parfaits demain, quelle partie de Phaire servirait encore ?*

| Fonction | Survit au test | Raison |
|---|---|---|
| Frontière réseau (NetworkPolicy, appels directs bloqués) | Oui | Hors du processus de l'agent |
| Décision OPA côté gateway, refus fail closed | Oui | Le contrôle ne peut pas être désactivé par l'agent ou son opérateur |
| Injection des secrets côté serveur (OpenBao) | Oui | Un harnais tourne avec l'agent ; il ne peut pas lui cacher un secret qu'il détient |
| Catalogue, cycle de vie, classification AI Act | Oui | Question d'organisation : qui a le droit d'exister et d'agir |
| Politiques centralisées pour des runtimes hétérogènes | Oui | Une politique, un format, au lieu de N configurations |
| Audit, export CSV, interface DPO, kill switch | Oui | Preuve tenue par une partie distincte de l'exécutant (RGPD, AI Act art. 12 et 14) |
| Liste d'outils autorisés côté agent | Non | Les harnais le font, souvent mieux |
| Expérience d'approbation HITL | Non | Le harnais connaît le contexte de la conversation |
| Relais MCP en tant que transport | Non | Commodité en voie de standardisation |

## Décision

### 1. L'application obligatoire reste hors du processus de l'agent

Un contrôle exécuté dans le harnais n'est **jamais** considéré comme une garantie de sécurité : il est configuré par celui qu'il doit contraindre et tombe avec lui (configuration erronée, agent compromis, script qui contourne le harnais). Les garanties de Phaire restent portées par la gateway, OPA et la NetworkPolicy. Les contrôles côté harnais servent au refus précoce et à l'expérience utilisateur.

### 2. L'IP se concentre sur le plan de contrôle de l'organisation

Les investissements vont en priorité aux fonctions qui survivent au test : catalogue et cycle de vie, politiques, preuve et audit, secrets, frontière réseau. Le relais MCP est traité comme une commodité : s'il existe un jour une passerelle standard qui expose les mêmes points d'extension (décision externe, injection de secret, traces), son adoption est envisageable sans remettre en cause le produit.

### 3. Les harnais deviennent des points d'application secondaires (orientation Phase 2)

La politique est définie une fois dans Phaire et propagée à deux niveaux :

- **gateway** : application obligatoire, inchangée ;
- **harnais** : la même politique, traduite dans le format du harnais (liste d'outils dérivée du catalogue, hook qui interroge la décision OPA), pour refuser plus tôt et afficher un motif clair à l'utilisateur.

Le format exact (endpoint d'export par agent, endpoint de décision pour les hooks) fera l'objet d'un ADR dédié quand un premier harnais sera intégré. Rien n'est implémenté par cet ADR.

### 4. Critère pour toute nouvelle fonction

Une nouvelle fonction est d'abord évaluée par le test des harnais parfaits. Si elle ne le passe pas, elle n'est développée que si elle est indispensable à court terme, et documentée comme telle.

## Alternatives considérées

- **Concurrencer les harnais sur leur terrain** (approbation dans l'interface de l'agent, gestion des permissions locales) : rejeté. Course perdue d'avance face aux éditeurs de harnais, et sans gain de sécurité.
- **S'appuyer uniquement sur les contrôles des harnais** : rejeté. Aucune frontière de confiance extérieure, politique éparpillée entre runtimes, aucune séparation entre l'exécutant et celui qui conserve la preuve.
- **Ne rien formaliser** : rejeté. Le discours « on protège des agents mal outillés » s'use à chaque version des harnais, et les choix d'investissement resteraient implicites.

## Conséquences

- Le positionnement public parle de **plan de contrôle de l'organisation au-dessus de n'importe quel harnais**, pas de correctif des agents.
- Plus les harnais progressent, plus Phaire gagne de points d'application, au lieu de devenir redondant.
- Le HITL reste appliqué par la gateway ; une approbation recueillie dans le harnais pourra plus tard alimenter la même file, sans remplacer la décision côté gateway.
- Travail futur : ADR d'intégration du premier harnais (export de politique, endpoint de décision pour hooks).
