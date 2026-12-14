# ADR-008: Phase 1 infrastructure — OVH Public Cloud, single-node k3s, Boot from Volume, TLS Ingress

> English translation. The original, in French, is [ADR-008-phase1-infra-ovh-k3s-ingress-tls.md](ADR-008-phase1-infra-ovh-k3s-ingress-tls.md).

## Status

Accepted

## Date

June 2026

## Context

Phase 0 runs on a local k3d cluster (the developer's Mac). For Phase 1 (internal MVP), the stack
must be deployed on infrastructure reachable from outside with TLS, while keeping costs under
control (no customer yet, internal validation use).

Constraints:
- tight budget: MVP without revenue, occasional use
- single tenant for now
- Kubernetes required (NetworkPolicies, Helm, existing manifests)
- EU hosting (sovereignty, GDPR compliance)
- no expensive managed services (OVH managed Kubernetes at ~€200/month cannot be justified)

## Decision

### Compute: OVH Public Cloud d2-8

Shared `d2-8` instance (4 vCPU, 8 GB RAM, Debian 13) on OVH Public Cloud.

- Cost: ~€20 excl. VAT/month when running, billed by the hour → **shelve/unshelve** through the
  OpenStack API to pay only for the volumes while the instance is suspended.
- No managed services: PostgreSQL, Langfuse and OpenBao run as pods, not as OVH SaaS (DBaaS, etc.).

### Storage: Boot from Volume (classic Cinder)

Two Cinder volumes (type `classic`, not `high-speed-gen2`):
- **Root** 20 GB — system + k3s + Docker images
- **Data** 10 GB — mounted on `/mnt/data`, `--default-local-storage-path` for k3s PVCs

Why boot from volume: the instance's local disk is destroyed on shelve. With BFV, the volumes
persist and the instance can be restarted cleanly.

`classic` volumes rather than `high-speed-gen2`: the storage workloads (PostgreSQL, OpenBao) are
lightly used, and the performance difference does not justify the extra cost.

### Kubernetes: single-node k3s

k3s (lightweight Kubernetes) rather than a multi-node cluster or a managed service.

- built-in Traefik ingress
- `local-path` StorageClass for PVCs (no Longhorn needed)
- kubeconfig exported to `~/.kube/phaire.yaml` (`export KUBECONFIG=~/.kube/phaire.yaml` in `~/.zshrc`)

### TLS: cert-manager + Let's Encrypt HTTP-01

- cert-manager v1.20.2, ClusterIssuer `letsencrypt-prod`
- HTTP-01 challenge through Traefik (port 80 reachable)
- Traefik `redirect-https` middleware for the HTTP→HTTPS redirect

DNS: BIND zone on a Netvolution server, wildcard records:
```
aigateway        IN  A  203.0.113.10
*.aigateway      IN  A  203.0.113.10
```

Exposed domains:
- `console.phaire.example.com` → console-frontend :80
- `traces.phaire.example.com` → langfuse :3000

### Images: GHCR linux/amd64

The custom images (console-backend, console-frontend, mcp-gateway, mock-mcp-server) are built on an
Apple Silicon Mac with `docker buildx build --platform linux/amd64 --push` and stored in
`ghcr.io/stanishumez/*:phase1` (public packages).

### Secrets: created imperatively, never in git

Every k8s secret is created with `kubectl create secret`, outside the manifests. The Phase 1
manifests (`infra/k8s/phase1/`) document the creation command in a comment but contain no
sensitive value.

Values kept outside the session: the OpenBao root token, the Shamir unseal keys and the GHCR PAT
are kept outside the repository, in an encrypted vault (location documented privately).

### OpenBao: standalone, Shamir 3-of-2

Standalone mode (file storage on a PVC) with 3 Shamir shares and a threshold of 2. Requires a
manual unseal (2 keys) after every pod restart. Acceptable in Phase 1 (internal use, rare restarts).

## Alternatives Considered

### OVH Managed Kubernetes (Kube)
- Pros: HA, no control plane to manage
- Cons: ~€200/month minimum (3 worker nodes), cannot be justified for an MVP without revenue
- Rejected: disproportionate cost

### OVH DBaaS (managed PostgreSQL)
- Pros: automatic backups, HA
- Cons: ~€50/month for very light use
- Rejected: same reason; PostgreSQL in a pod with a PVC is enough for Phase 1

### high-speed-gen2 for the Cinder volumes
- Pros: much better IO performance
- Cons: extra cost (~4× the price per GB-hour) for almost idle workloads
- Rejected: the workloads (PostgreSQL + OpenBao) do not justify the performance difference

### Wildcard DNS vs individual records
- Wildcard `*.phaire.example.com` chosen to make future subdomains easy to add

## Consequences

- The instance must be unsealed after every `unshelve` (OpenBao Shamir 3-of-2)
- PVCs survive shelve/unshelve (Boot from Volume), data is preserved
- `KUBECONFIG=~/.kube/phaire.yaml` must be exported in every terminal (risk of confusion with the
  Phase 0 k3d context if misconfigured)
- Images must be built with `--platform linux/amd64` from an Apple Silicon Mac
- Secrets are never in git — the recreation procedure is documented in
  `infra/k8s/phase1/platform/*.yaml` (comments) and in the README
