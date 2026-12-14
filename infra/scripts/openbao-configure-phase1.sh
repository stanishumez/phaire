#!/bin/sh
# Configuration OpenBao Phase 1 — à exécuter via kubectl exec après init + unseal.
# Usage : kubectl exec -n platform openbao-0 -- sh -s < infra/scripts/openbao-configure-phase1.sh
#
# Prérequis :
#   1. bao operator init -key-shares=3 -key-threshold=2   (fait une seule fois)
#   2. bao operator unseal  (2x avec deux unseal keys distinctes)
#   3. Exporter BAO_TOKEN avec le root token généré à l'init
set -e

: "${BAO_TOKEN:?Exporter BAO_TOKEN avec le root token OpenBao}"

export BAO_ADDR="http://127.0.0.1:8200"

# Récupérer le mot de passe PostgreSQL depuis le secret Kubernetes
# (exécuté depuis le pod — nécessite que le SA ait accès au secret, ou passer en var)
: "${POSTGRES_PASSWORD:?Exporter POSTGRES_PASSWORD (kubectl get secret postgres-root -n platform -o jsonpath='{.data.POSTGRES_PASSWORD}' | base64 -d)}"

echo "==> Auth Kubernetes"
bao auth enable kubernetes 2>/dev/null && echo "   activée" || echo "   déjà activée"

bao write auth/kubernetes/config \
  kubernetes_host="https://kubernetes.default.svc:443" \
  kubernetes_ca_cert=@/var/run/secrets/kubernetes.io/serviceaccount/ca.crt \
  token_reviewer_jwt=@/var/run/secrets/kubernetes.io/serviceaccount/token

echo "==> Moteur de secrets database"
bao secrets enable database 2>/dev/null && echo "   activé" || echo "   déjà activé"

echo "==> Connexion PostgreSQL"
bao write database/config/phaire-db \
  plugin_name=postgresql-database-plugin \
  allowed_roles="demo-agent" \
  connection_url="postgresql://{{username}}:{{password}}@postgres.platform.svc.cluster.local:5432/phaire?sslmode=disable" \
  username="postgres" \
  password="${POSTGRES_PASSWORD}"

echo "==> Rôle dynamique (TTL 15m)"
bao write database/roles/demo-agent \
  db_name=phaire-db \
  creation_statements="CREATE ROLE \"{{name}}\" WITH LOGIN PASSWORD '{{password}}' VALID UNTIL '{{expiration}}'; GRANT SELECT ON ALL TABLES IN SCHEMA public TO \"{{name}}\";" \
  default_ttl="15m" \
  max_ttl="1h"

echo "==> Policy demo-agent"
bao policy write demo-agent - <<'POLICY'
path "database/creds/demo-agent" {
  capabilities = ["read"]
}
POLICY

echo "==> Rôle Kubernetes auth"
bao write auth/kubernetes/role/demo-agent \
  bound_service_account_names=demo-agent \
  bound_service_account_namespaces=agents \
  policies=demo-agent \
  ttl=1h

echo "==> KV secret mock-db"
bao secrets enable -path=secret kv-v2 2>/dev/null && echo "   kv-v2 activé" || echo "   kv-v2 déjà activé"
bao kv put secret/mock-db token="mock-db-secret-phase1"

echo ""
echo "OpenBao configuré :"
echo "  • Auth Kubernetes activée"
echo "  • Dynamic secrets PostgreSQL : rôle demo-agent (TTL 15m)"
echo "  • Kubernetes role : SA demo-agent/agents → policy demo-agent"
echo "  • KV secret : secret/mock-db"
