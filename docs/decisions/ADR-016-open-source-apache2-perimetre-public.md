# ADR-016 : Publication open source sous Apache 2.0, périmètre public et dépôt à historique neuf

> Version anglaise : [ADR-016-open-source-apache2-perimetre-public.en.md](ADR-016-open-source-apache2-perimetre-public.en.md).

## Statut
Proposé

## Date
2026-12-14

## Contexte

Phaire n'est pas destiné à la vente. Le document d'architecture prévoyait déjà une ligne « architecture de référence open source » (L1). Publier le code sert la communauté du logiciel libre et donne aux articles une base vérifiable : un outil de gouvernance inspire plus confiance quand on peut le lire.

Le dépôt actuel mêle le code de la plateforme et des éléments qui ne doivent pas être publiés :

- documents commerciaux et de recherche : document produit, études (écosystème, MCPHub, Auto-Ontology, AI-Infra-Guard, Uber ADR), offre du document d'architecture, présentation, idées ;
- polices du PDF (licence commerciale, redistribution non autorisée) et logo Netvolution ;
- valeurs du déploiement réel : domaine réel, adresse IP publique (ADR-008), adresse e-mail ;
- détails de sécurité opérationnelle dans `CLAUDE.md` (lieu de conservation du token racine et des clés de descellement).

Ces éléments figurent dans l'historique git : les retirer de l'arbre ne suffit pas. Un scan gitleaks de l'historique complet (67 commits) ne trouve aucun secret.

La préparation a aussi révélé des valeurs par défaut publiques dangereuses dans le backend : mot de passe d'amorçage `{noop}changeme-phase0`, token n8n `n8n-dev-token-change-me`, mot de passe PostgreSQL. La variable `ADMIN_BOOTSTRAP_PASSWORD` des manifests n'était reliée à aucune propriété Spring : le mot de passe par défaut s'appliquait aussi en Phase 1.

## Décision

### 1. Licence Apache 2.0

- Concession de brevets par chaque contributeur, perdue en cas d'action en contrefaçon : pertinent dans la sécurité et l'IA, et préféré par les services juridiques des entreprises.
- Section 6 : la licence n'accorde aucun droit sur les marques ; « Netvolution » et le logo restent réservés (`NOTICE`).
- Cohérent avec l'écosystème (Spring, OPA, Kubernetes) et compatible avec toutes les dépendances.
- Le package `n8n-nodes-phaire` passe de MIT à Apache 2.0. Ses dépendances n8n restent sous la licence d'n8n (Sustainable Use License, non libre), ce que le README signale.

### 2. Périmètre public (liste blanche)

| Public | Privé |
|---|---|
| `console/`, `gateway/`, `policies/`, `n8n-nodes/`, `agents/`, `infra/`, `Taskfile.yml` (sans la compilation PDF) | `docs/produit-*`, `docs/etude-*`, `docs/ecosysteme-*`, `docs/architecture-ai-governance.*` |
| `docs/decisions/` (ADR) | `docs/idees/`, `presentation/` |
| `docs/design-system.md`, `docs/glossaire-acronymes.md`, `docs/sdd-*.md`, `docs/sprint5-console-technique.md` | `docs/fonts/`, `docs/assets/`, `docs/build/` |
| `README.md` (anglais), `LICENSE`, `NOTICE`, `SECURITY.md` (depuis `oss/`) | `CLAUDE.md`, `README.md` français actuel |

Le domaine, l'IP et l'e-mail réels sont remplacés à l'export par des valeurs de documentation (`phaire.example.com`, `203.0.113.10`, `admin@example.com`). Un document d'architecture purement technique pourra rejoindre le périmètre public plus tard.

### 3. Nouveau dépôt public à historique neuf

- `oss/export.sh <dossier>` assemble l'arbre public depuis le commit courant, applique les remplacements, refuse l'export si un élément privé subsiste, puis lance gitleaks.
- Le dépôt public part d'un commit initial unique. Pas de réécriture d'historique (`git filter-repo`) : plus sûr, rien à oublier dans les anciens commits.
- Après la publication, le développement se fait dans le dépôt public. Ce dépôt-ci devient privé et documentaire (recherche, commercial, idées), avec les valeurs du déploiement réel (domaine, e-mail) dans un overlay de déploiement privé.

### 4. Aucune valeur par défaut exploitable

- Mot de passe d'amorçage et token n8n sans valeur par défaut : non configurés, la connexion correspondante est refusée (fail closed). Comparaison du token n8n à temps constant.
- `ADMIN_BOOTSTRAP_PASSWORD` est désormais relié à `phaire.console.admin-bootstrap-password`.
- Mot de passe PostgreSQL obligatoire. Les manifests Phase 0 (k3d local) gardent des identifiants jetables, signalés comme tels dans le README.
- URL Langfuse de la console fixée au build (`VITE_LANGFUSE_URL`) au lieu d'être codée en dur.

### 5. Positionnement, objectifs et nom

- **Positionnement** : une *architecture de référence exécutable*, ni produit ni simple PoC. La valeur publiée tient autant aux arbitrages (ADR, limites connues, hypothèses de sécurité) qu'au code. Le dépôt est aussi conçu pour être lu par des agents (`AGENTS.md`, ADR, contrats d'interface).
- **Objectifs**, dans l'ordre : crédibilité de l'auteur, diffusion des idées d'architecture, échanges avec des pairs (architectes, RSSI, platform engineers), réutilisation partielle. L'adoption de la plateforme complète et une communauté de contributeurs ne sont pas des critères de réussite.
- **Auteur** : le projet est publié sous le nom de Stanis Humez (compte GitHub personnel, renommé avant publication) ; Netvolution peut apparaître comme structure de prestation.
- **Nom : Phaire.** Trois lectures : *phare* (le repère), *faire* (une architecture qu'on exécute), *fair* pour un anglophone (une autorité qui reste à l'organisation et s'exerce loyalement). Le logo met en valeur les lettres *AI* (Ph**AI**re). Un sous-titre technique explicite porte la description et le référencement. Il remplace « AIGateway », qui se confond avec des produits existants et met en avant le relais, la partie la plus banale (ADR-015).
- **Thèse** : *Autonomy without surrendering authority* : les agents sont autonomes dans leur exécution, l'autorité reste à l'organisation.

Renommage effectué avant la publication : packages Java `org.humez.phaire` (domaine de l'auteur), `n8n-nodes-phaire`, propriétés `phaire.*` et variables `PHAIRE_*`, paquets Rego `phaire.*` (migration Flyway V13 pour les politiques stockées), images, cluster k3d, clé `localStorage` `phaire.lang`. Le domaine réel du déploiement Phase 1 et le dépôt privé ne changent pas.

## Alternatives considérées

- **MIT** : plus courte, mais sans clause de brevets ni exclusion explicite des marques. Rien de plus pour ce projet.
- **AGPL** : protège contre une reprise en service fermé, mais freine l'adoption en entreprise. Contraire à l'objectif de contribution simple.
- **Rendre public le dépôt actuel** : expose l'historique (documents commerciaux, polices sous licence, infrastructure réelle).
- **Réécrire l'historique** (`git filter-repo`) : possible, mais le moindre oubli est publié pour toujours ; l'historique privé n'a pas de valeur pour un lecteur extérieur.
- **Deux dépôts synchronisés en continu** : double maintenance permanente, rejetée au profit d'un basculement unique.
- Nom : écartés pour connotation, banalité ou collision : Cadastre, Vigie, Livre de bord, Main courante, Phare, Opaline, Prisme (PRISM), Amer, Modulor, Fanal (`aquasecurity/fanal`), noms forgés sur des racines latines (Mandatys, Custodex…). Disponibilité vérifiée le 2026-12-14 : aucun projet ni marque « Phaire » trouvé par recherche web, rien sur GitHub ni npm ; `phaire.com` (2021) et `phaire.eu` déjà enregistrés, `.fr`, `.org`, `.io`, `.ai` apparemment libres. Recherche de marques INPI / EUIPO restant à faire.

## Conséquences

- Les illustrations `console/frontend/public/bg-*` sont de l'auteur : publiables.
- Les liens des ADR vers le document d'architecture deviennent des références sans cible dans le dépôt public.
- La correction de `ADMIN_BOOTSTRAP_PASSWORD` doit être déployée en Phase 1, et le compte d'amorçage vérifié.
- Un `AGENTS.md` public, sans détails opérationnels, sera écrit dans le nouveau dépôt ; un `CLAUDE.md` l'importe.
- Les ADR sont traduits en anglais (`ADR-NNN-*.en.md`, à côté de l'original français) ; le README public et `AGENTS.md` sont en anglais (cohérent avec ADR-013). Les autres notes techniques restent en français.
- Un nouvel ADR est rédigé dans une langue et traduit dans la même PR.
