# ADR-008 : Infra Phase 1 — OVH Public Cloud, k3s single-node, Boot from Volume, Ingress TLS

> Version anglaise : [ADR-008-phase1-infra-ovh-k3s-ingress-tls.en.md](ADR-008-phase1-infra-ovh-k3s-ingress-tls.en.md).

## Status

Accepted

## Date

Juin 2026

## Contexte

La Phase 0 tourne sur un cluster k3d local (Mac du développeur). Pour la Phase 1 (MVP interne), le stack doit être déployé sur une infrastructure accessible depuis l'extérieur avec TLS, tout en maîtrisant les coûts (pas de client derrière, usage interne de validation).

Contraintes :
- Budget serré : MVP sans revenu, usage sporadique
- Single tenant pour l'instant
- Kubernetes requis (NetworkPolicies, Helm, manifests existants)
- Hébergement UE (souveraineté, conformité RGPD)
- Pas de services managés coûteux (Kubernetes managé OVH à ~200€/mois non justifiable)

## Décision

### Compute : OVH Public Cloud d2-8

Instance partagée `d2-8` (4 vCPU, 8 Go RAM, Debian 13) sur OVH Public Cloud.

- Coût : ~20 €HT/mois actif, facturation à l'heure → **shelve/unshelve** via API OpenStack pour ne payer que les volumes quand l'instance est suspendue.
- Pas de services managés : PostgreSQL, Langfuse, OpenBao tournent en pods, pas en SaaS OVH (DBaaS, etc.).

### Stockage : Boot from Volume (Cinder classic)

Deux volumes Cinder (type `classic`, non `high-speed-gen2`) :
- **Root** 20 Go — système + k3s + images Docker
- **Data** 10 Go — monté sur `/mnt/data`, `--default-local-storage-path` pour k3s PVC

Rationale boot-from-volume : le disque local d'instance est détruit au shelve. Avec BFV, les volumes persistent et l'instance peut être relancée proprement.

Volumes `classic` choisis sur `high-speed-gen2` : les workloads stockage (postgres, openbao) sont peu sollicitées, le différentiel de performance ne justifie pas le surcoût.

### Kubernetes : k3s single-node

k3s (lightweight Kubernetes) plutôt qu'un cluster multi-nœuds ou un service managé.

- Traefik ingress intégré
- `local-path` StorageClass pour les PVC (pas de Longhorn nécessaire)
- Kubeconfig exporté dans `~/.kube/phaire.yaml` (`export KUBECONFIG=~/.kube/phaire.yaml` dans `~/.zshrc`)

### TLS : cert-manager + Let's Encrypt HTTP-01

- cert-manager v1.20.2, ClusterIssuer `letsencrypt-prod`
- Challenge HTTP-01 via Traefik (port 80 accessible)
- Middleware Traefik `redirect-https` pour la redirection HTTP→HTTPS

DNS : zone BIND sur serveur Netvolution, entrées wildcard :
```
aigateway        IN  A  203.0.113.10
*.aigateway      IN  A  203.0.113.10
```

Domaines exposés :
- `console.phaire.example.com` → console-frontend :80
- `traces.phaire.example.com` → langfuse :3000

### Images : GHCR linux/amd64

Les images custom (console-backend, console-frontend, mcp-gateway, mock-mcp-server) sont buildées sur Mac Apple Silicon avec `docker buildx build --platform linux/amd64 --push` et stockées dans `ghcr.io/stanishumez/*:phase1` (packages publics).

### Secrets : création impérative, jamais en git

Tous les secrets k8s sont créés via `kubectl create secret` en dehors des manifests. Les manifests Phase 1 (`infra/k8s/phase1/`) documentent en commentaire la commande de création mais ne contiennent aucune valeur sensible.

Valeurs hors session : token root OpenBao, clés de descellement Shamir et PAT GHCR conservés hors du dépôt, dans un coffre chiffré (emplacement documenté en privé).

### OpenBao : standalone Shamir 3-of-2

Mode standalone (storage file sur PVC) avec 3 parts Shamir, threshold 2. Nécessite un unseal manuel (2 clés) après chaque redémarrage du pod. Acceptable en Phase 1 (usage interne, redémarrages rares).

## Alternatives considérées

### OVH Managed Kubernetes (Kube)
- Pros : HA, pas de gestion du plan de contrôle
- Cons : ~200 €/mois minimum (3 nœuds worker), non justifiable pour un MVP sans revenu
- Rejeté : coût disproportionné

### OVH DBaaS (PostgreSQL managé)
- Pros : backup automatique, HA
- Cons : ~50 €/mois pour un usage très faible
- Rejeté : idem, PostgreSQL en pod avec PVC suffit pour la Phase 1

### high-speed-gen2 pour les volumes Cinder
- Pros : performances IO bien supérieures
- Cons : surcoût (~4× sur le prix par Go-heure) pour des workloads quasi dormants
- Rejeté : les usages (PostgreSQL + OpenBao) ne justifient pas le delta de performance

### Wildcard DNS vs entrées individuelles
- Wildcard `*.phaire.example.com` choisi pour simplifier l'ajout de futurs sous-domaines

## Conséquences

- L'instance doit être unsealed après chaque `unshelve` (OpenBao Shamir 3-of-2)
- Les PVC survivent au shelve/unshelve (Boot from Volume), les données sont préservées
- `KUBECONFIG=~/.kube/phaire.yaml` doit être exporté dans chaque terminal (risque de confusion avec le contexte k3d Phase 0 si mal configuré)
- Les images doivent être buildées `--platform linux/amd64` depuis Mac Apple Silicon
- Les secrets ne sont jamais dans git — la procédure de recréation est documentée dans `infra/k8s/phase1/platform/*.yaml` (commentaires) et dans le README
