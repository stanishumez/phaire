# ADR-018 : Solo.io — agentgateway candidat plan de données, Phaire reste plan de décision

> Version anglaise : [ADR-018-solo-io-agentgateway-plan-de-donnees.en.md](ADR-018-solo-io-agentgateway-plan-de-donnees.en.md).

## Statut
Proposé

## Date
2026-12-20

## Contexte

Solo.io publie plusieurs projets open source qui recouvrent des couches de Phaire :

- **agentgateway** (Linux Foundation en 2025, projet de l'Agentic AI Foundation en 2026, Apache 2.0) : proxy MCP, A2A et LLM, fédération de serveurs MCP, OpenAPI vers MCP, autorisation externe (`extAuthz`), traces, déploiement Kubernetes ou autonome ;
- **Agent Substrate** (CNCF, 1.0 en novembre 2026, co-maintenu par Google et Solo.io) : exécution isolée des agents (gVisor ou microVM), dont dépend Google AX ;
- **kagent** 1.0 (CNCF Sandbox) : harnais Kubernetes avec HITL et propriété OIDC des agents ;
- **agentregistry** (contribué à la CNCF en 2026) : registre d'agents, d'outils MCP et de skills ;
- des éditions Enterprise qui ajoutent contrôle d'accès, traces et évaluations.

L'ADR-015 classe le relais MCP parmi les commodités et prévoit l'adoption d'une passerelle standard si elle expose les mêmes points d'extension. agentgateway est aujourd'hui le meilleur candidat à ce rôle. Le §7.4 prévoit aussi un A2A Gateway, qu'agentgateway couvre déjà côté transport.

Sources : documentation officielle d'agentgateway, annonce kagent 1.0 de Solo.io (10 novembre 2026), README de Google AX ; analyse détaillée dans l'étude d'écosystème interne.

## Décision

### 1. Séparation plan de décision / plan de données

Phaire garde le catalogue, la décision (résolution de l'agent puis OPA, fail closed), le HITL, l'injection des secrets OpenBao, l'audit et le kill switch. Un proxy tiers peut porter le transport MCP, A2A et LLM s'il délègue chaque décision à Phaire.

### 2. agentgateway est le candidat de plan de données, sous condition de PoC

Le PoC est accepté si :

1. `extAuthz` délègue chaque appel d'outil à un endpoint de décision Phaire, avec refus si Phaire est injoignable ;
2. un outil soumis à HITL ne peut pas s'exécuter sans approbation (hypothèse : ces outils restent routés vers le gateway Phaire, placé derrière agentgateway) ;
3. les credentials injectés proviennent d'OpenBao ;
4. les spans OpenTelemetry se rattachent à la trace Langfuse du run ;
5. un agent ne peut pas joindre un serveur MCP sans passer par agentgateway (NetworkPolicy) ;
6. aucune fonction Enterprise n'est nécessaire.

En cas d'échec, le gateway Phaire actuel reste le plan de données. Le futur A2A Gateway (§7.4) suit la même règle : on teste agentgateway avant de développer un transport A2A.

### 3. Les autres projets Solo.io restent sous la gouvernance

- Agent Substrate et kagent sont des runtimes candidats. kagent est un harnais au sens de l'ADR-015 : ses approbations ne remplacent pas la décision côté gateway.
- agentregistry peut alimenter le catalogue en fiches `PROPOSED`. Il ne donne aucun droit.
- agentevals se range avec la qualification (AI-Infra-Guard), en veille.
- kgateway n'apporte rien face à Traefik.

### 4. Pas de dépendance aux éditions Enterprise

Seuls les projets sous gouvernance Linux Foundation ou CNCF, en Apache 2.0, sont envisagés. Les éditions Enterprise de Solo.io sont traitées comme concurrence.

## Alternatives considérées

- **Ignorer Solo.io** : rejeté. Le relais MCP devient une commodité, et le maintenir seul coûte sans renforcer la valeur du produit (ADR-015).
- **Adopter la pile Solo.io complète, Enterprise compris** : rejeté. Dépendance à un éditeur américain sur la couche présentée comme souveraine, et recouvrement direct avec la console.
- **Remplacer le gateway Phaire par agentgateway sans PoC** : rejeté. Le HITL et l'injection OpenBao ne sont pas démontrés par la documentation.

## Conséquences

- Le positionnement public présente Phaire comme compatible avec agentgateway, pas en concurrence sur le transport.
- Travail futur : endpoint de décision Phaire utilisable par `extAuthz` (aujourd'hui, la décision est appelée dans le processus du gateway, `gateway/src/policy.ts`), puis PoC sur le serveur MCP de démonstration.
- Risque commercial : les éditions Enterprise de Solo.io couvrent une partie de la gouvernance. La différenciation de Phaire reste le catalogue AI Act, la preuve RGPD et la souveraineté.
- Rien n'est implémenté par cet ADR.
