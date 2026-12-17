# ADR-017 : Droits des clés derrière la gateway — moindre privilège pour la gateway et à la source

> Version anglaise : [ADR-017-droits-cles-derriere-gateway.en.md](ADR-017-droits-cles-derriere-gateway.en.md).

## Statut
Accepté pour la section 1 (implémentée) ; sections 2 à 4 proposées.

## Date
2026-12-17

## Contexte

Remarque reçue après la publication : *« Même avec une passerelle MCP, il faut vérifier les droits associés aux clés API utilisées derrière. Une clé trop permissive reste un risque pour l'entreprise. »*

La remarque est juste. La gateway réduit **qui** peut utiliser une clé et **quand** : l'agent ne la voit jamais, elle n'est injectée que si l'agent est au catalogue avec le bon statut, que l'outil lui est accordé, qu'OPA l'autorise et, pour les actions sensibles, qu'un humain a validé. Elle ne réduit pas **ce que la clé permet de faire** chez le service appelé : un appel autorisé s'exécute avec tous les droits de la clé.

En vérifiant le code, quatre points :

1. **La gateway lisait OpenBao avec le token root** (`openBaoToken` dans sa configuration). Une gateway compromise donnait accès à tout le coffre : c'est le risque décrit par la remarque, appliqué à notre propre composant.
2. **Le registre d'outils ne dit rien des droits de la clé.** Il indique où le secret se trouve (chemin, clé, paramètre), pas ce qu'il autorise ni qui en répond.
3. **Une clé par outil, partagée par tous les agents.** Le service appelé ne sait pas quel agent agit et ne peut pas restreindre agent par agent.
4. **Une seule clé fournisseur pour les modèles** dans LiteLLM, sans clés virtuelles par agent ni budget.

Le bon modèle existe déjà dans le dépôt, sans être branché sur la gateway : le rôle OpenBao `demo-agent` génère des identifiants PostgreSQL à la volée, en lecture seule, valables 15 minutes.

## Décision

### 1. La gateway n'a que les droits dont elle a besoin (implémenté)

- La gateway s'authentifie auprès d'OpenBao avec son compte de service Kubernetes `mcp-gateway` (auth Kubernetes, rôle `mcp-gateway`), et non plus avec un token statique.
- Sa politique OpenBao n'autorise que la **lecture** de `secret/data/tools/*`. Les secrets injectés dans les outils sont rangés sous `secret/tools/<nom>`.
- Le token obtenu est gardé en mémoire jusqu'à 30 secondes avant son expiration (TTL 1 h), puis renouvelé par un nouveau login. Un refus 403 vide le cache : le prochain appel refait un login. Le JWT du compte de service est relu à chaque login, car le kubelet le fait tourner.
- Sans rôle ni token configuré, l'injection échoue et l'appel d'outil est refusé (fail closed). Le token statique `openBaoToken` reste accepté uniquement pour le développement local hors Kubernetes.

### 2. Le moindre privilège d'une clé se règle à la source

Phaire ne peut pas réduire les droits d'une clé chez un service tiers, et aucun standard ne permet de les vérifier automatiquement. Règle retenue pour toute clé injectée par la gateway :

- elle est **dédiée à Phaire** (ni partagée avec des humains, ni avec d'autres applications), pour que sa révocation et ses journaux soient sans ambiguïté ;
- elle est **limitée aux besoins de l'outil** qui l'utilise (lecture seule si l'outil ne fait que lire) ;
- les **identifiants temporaires** générés par OpenBao (moteurs database, cloud) sont préférés aux clés statiques chaque fois que le service le permet.

### 3. Déclarer la portée de la clé dans le registre (proposé)

Le registre d'outils recevra, pour chaque outil qui utilise un secret : la portée déclarée de la clé, son responsable et sa date d'expiration ou de rotation. Ces informations sont visibles dans la console et dans l'export d'audit. Un outil qui nécessite un secret ne peut pas être activé sans elles. Phaire ne vérifie pas la déclaration ; il la rend obligatoire, visible et auditable, ce qui relève du plan de contrôle de l'organisation (ADR-015).

### 4. Des identifiants par agent (proposé)

À terme, chaque agent reçoit ses propres identifiants pour un outil donné (chemin OpenBao par agent, ou rôle dynamique par agent), pour que le service appelé puisse attribuer et restreindre chaque action. Côté modèles : clés virtuelles LiteLLM par agent, avec budget. Ces deux points feront l'objet d'un travail dédié.

## Alternatives considérées

- **Garder un token root, ou un token à large politique stocké dans un secret Kubernetes** : rejeté. Token statique de longue durée, à gérer et à faire tourner à la main ; l'auth Kubernetes s'appuie sur une identité déjà présente et renouvelée par le kubelet.
- **Sidecar OpenBao Agent** : rejeté pour l'instant. Composant supplémentaire pour un besoin couvert par un appel de login et un cache.
- **Vérifier automatiquement les droits des clés chez les fournisseurs** : rejeté. Pas d'API commune ; chaque fournisseur expose (ou non) ses portées à sa manière.
- **Ne rien changer et documenter** : rejeté pour le point 1, qui contredisait directement l'invariant « les secrets n'atteignent jamais l'agent » en concentrant tout le coffre dans la gateway.

## Conséquences

- **Changement non rétrocompatible.** Les secrets d'outils doivent être déplacés sous `secret/tools/` et le chemin mis à jour dans la console (`/tools`). Pour la démo : `secret/data/mock-db` devient `secret/data/tools/mock-db`. Les scripts `infra/scripts/openbao-configure*.sh` créent la politique et le rôle `mcp-gateway` ; ils doivent être relancés.
- La configuration de la gateway ne contient plus aucun token OpenBao en Phase 1.
- Une gateway compromise n'expose plus tout le coffre, mais expose encore **tous les secrets d'outils**. La section 4 réduira cette surface.
- Le README mentionne la limite dans les limitations connues : la gateway ne réduit pas les droits d'une clé chez le service appelé.
- Travail futur : sections 3 et 4 (champs de portée dans le registre et migration Flyway, identifiants par agent, clés virtuelles LiteLLM).
