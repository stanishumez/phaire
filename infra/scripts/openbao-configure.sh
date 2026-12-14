#!/bin/sh
# Script exécuté à l'intérieur du pod OpenBao via kubectl exec.
# OpenBao est en mode dev : déjà initialisé, déjà descellé, token root = "root".
set -e

export BAO_ADDR="http://127.0.0.1:8200"
export BAO_TOKEN="root"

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
  password="changeme-phase0"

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

echo "==> KV secret mock-db (injecté par le MCP Gateway dans data__query)"
bao secrets enable -path=secret kv-v2 2>/dev/null && echo "   kv-v2 activé" || echo "   kv-v2 déjà activé"
bao kv put secret/mock-db token="mock-db-secret-phase0"

echo ""
echo "OpenBao configuré :"
echo "  • Auth Kubernetes activée"
echo "  • Dynamic secrets PostgreSQL : rôle demo-agent (TTL 15m)"
echo "  • Kubernetes role : SA demo-agent/agents → policy demo-agent"
echo "  • KV secret : secret/mock-db (token MCP Gateway Sprint 4)"
