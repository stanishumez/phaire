# SDD-010 — Phaire n8n Integration

## Statut

Proposed

## Objectif

Permettre l'intégration native de n8n avec Phaire afin que chaque workflow n8n puisse être traité comme un agent gouverné.

Le connecteur doit permettre :

- l'enregistrement des workflows comme agents
- l'utilisation du MCP Gateway
- l'application des politiques OPA
- la traçabilité des exécutions
- l'intégration HITL
- l'audit des actions

Le connecteur ne doit jamais contourner les mécanismes de gouvernance.

Tous les appels LLM et tous les appels tools doivent continuer à passer par Phaire.

---

# Contexte

Aujourd'hui un utilisateur n8n peut :

- appeler OpenAI directement
- appeler un CRM directement
- appeler Slack directement

Cela génère :

- Shadow AI
- Agent Sprawl
- absence d'audit
- absence de contrôle des coûts
- absence de gouvernance

Phaire doit devenir le point de contrôle unique.

---

# Architecture cible

text n8n Workflow         │         ▼ Phaire n8n Nodes         │         ▼ Phaire Control Plane         │  ┌──────┼───────┐  │      │       │  ▼      ▼       ▼  OPA   MCP    LiteLLM       Gateway 

---

# Composants

Créer un package :

text @n8n-nodes-phaire 

compatible :

- n8n latest stable
- NodeJS 22
- TypeScript strict mode

Aucun usage de any.

---

# Node 1 — Register Agent

## Objectif

Déclarer un workflow n8n comme agent dans Phaire.

## Paramètres

### Agent Identity

- Agent Name
- Technical Identifier
- Description

### Ownership

- Business Owner
- Technical Owner

### Governance

- Environment
  - DEV
  - STAGING
  - PROD

- Risk Level
  - LOW
  - MEDIUM
  - HIGH
  - CRITICAL

- AI Act Classification
  - NONE
  - LIMITED
  - HIGH_RISK
  - PROHIBITED

### Logging

- FULL
- PSEUDONYMISED
- METADATA_ONLY

### Retention

- Retention Days

## Résultat

Retourner :

json {   "agentId": "...",   "status": "PROPOSED" } 

## Cas d'usage

Déploiement initial d'un workflow métier.

---

# Node 2 — Agent Context

## Objectif

Récupérer la configuration de gouvernance de l'agent courant.

## Sortie

json {   "agentId": "...",   "status": "...",   "riskLevel": "...",   "environment": "...",   "allowedTools": [],   "allowedModels": [] } 

## Usage

Permettre au workflow d'adapter son comportement.

---

# Node 3 — Tool Call

## Objectif

Exécuter un outil via MCP Gateway.

## Paramètres

- Tool Name
- Payload

## Comportement

Le node doit automatiquement transmettre :

json {   "agentId": "...",   "workflowId": "...",   "executionId": "...",   "toolName": "...",   "arguments": {} } 

au MCP Gateway.

Le workflow ne doit jamais appeler directement un serveur MCP.

## Traitement

Le Gateway :

- vérifie OPA
- injecte les secrets
- déclenche HITL si nécessaire
- envoie vers le serveur MCP cible

## Sortie

Résultat normalisé du tool.

---

# Node 4 — LLM Completion

## Objectif

Utiliser LiteLLM via Phaire.

## Paramètres

- Model
- System Prompt
- User Prompt

## Comportement

Tous les appels passent par :

text Phaire → LiteLLM → Provider 

Le node ne doit jamais accepter une API Key OpenAI ou Gemini.

## Vérifications

OPA doit pouvoir :

- autoriser
- refuser
- limiter certains modèles

---

# Node 5 — HITL Request

## Objectif

Soumettre explicitement une demande de validation humaine.

## Paramètres

- Title
- Description
- Risk Level
- Payload

## Comportement

Créer une demande HITL.

Le workflow peut :

- attendre
- être suspendu
- reprendre après décision

## Réponse

json {   "status": "APPROVED" } 

ou

json {   "status": "REJECTED" } 

---

# Node 6 — Governance Event

## Objectif

Émettre un événement métier traçable.

## Cas d'usage

- changement de statut
- décision métier
- génération document
- envoi contrat

## Exemple

json {   "eventType": "CONTRACT_GENERATED",   "customerId": "...",   "metadata": {} } 

Les événements apparaissent dans la vue Activity.

---

# Synchronisation automatique n8n

## Objectif

Découvrir automatiquement les workflows n8n.

## Mode lecture seule

Phaire peut interroger l'API n8n.

Informations récupérées :

- workflow id
- nom
- propriétaire
- date création
- date modification
- statut actif

## Affichage

Console :

text Detected Workflows  Lead Qualification Customer Support Invoice Processing 

## Action

Transformer un workflow détecté en agent gouverné.

---

# Mapping n8n → Agent

Chaque workflow peut être associé à :

json {   "workflowId": "...",   "agentId": "...",   "environment": "DEV" } 

Relation :

1 workflow = 1 agent

Version future :

n workflows → 1 agent

hors périmètre.

---

# Traçabilité

Chaque exécution doit générer :

json {   "workflowId": "...",   "executionId": "...",   "agentId": "...",   "startedAt": "...",   "endedAt": "...",   "status": "SUCCESS" } 

visible dans :

- Activity
- Langfuse

---

# Sécurité

## Interdictions

Le package ne doit jamais :

- stocker des secrets
- stocker des clés LLM
- appeler OpenAI directement
- appeler Gemini directement
- appeler un serveur MCP directement

## Obligations

Tous les flux passent par :

text Phaire 

---

# UX attendue

Un utilisateur n8n doit pouvoir :

1. Créer un workflow.
2. Ajouter "Register Agent".
3. Ajouter "Tool Call".
4. Ajouter "LLM Completion".
5. Déployer.

Résultat :

L'agent apparaît automatiquement dans le catalogue Phaire.

Toutes les actions sont gouvernées.

---

# Critères d'acceptation

- Package installable dans n8n.
- Build TypeScript strict.
- Aucun any.
- Register Agent fonctionnel.
- Tool Call via MCP Gateway fonctionnel.
- LLM Completion via LiteLLM fonctionnel.
- HITL fonctionnel.
- Synchronisation workflows fonctionnelle.
- Traces visibles dans Langfuse.
- Activité visible dans Phaire.
- Aucun appel direct fournisseur ou outil.

# Résultat attendu

n8n devient un runtime agentique gouverné par Phaire.

L'utilisateur construit ses workflows dans n8n.

La gouvernance, la sécurité, l'audit, le contrôle des coûts et le HITL restent centralisés dans Phaire.
