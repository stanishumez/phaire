import fs from "fs";

export interface SecretInjectionConfig {
  vaultPath: string;  // e.g. "secret/data/tools/mock-db" — the gateway may only read secret/data/tools/* (ADR-017)
  paramName: string;  // argument name injected in the tool call
  vaultKey: string;   // key inside the KV secret
}

export interface OpenBaoAuth {
  url: string;
  role?: string;   // Kubernetes auth role (ADR-017): the gateway logs in with its service account
  token?: string;  // static token, local development outside Kubernetes only
}

const SA_TOKEN_PATH = process.env.SA_TOKEN_PATH ?? "/var/run/secrets/kubernetes.io/serviceaccount/token";
let cached: { token: string; expiresAt: number } | undefined;

/** Token OpenBao de la gateway : login Kubernetes mis en cache jusqu'à 30 s avant expiration. */
export async function openBaoToken(auth: OpenBaoAuth, now = Date.now()): Promise<string> {
  if (!auth.role) {
    if (!auth.token) throw new Error("OpenBao: neither openBaoRole nor openBaoToken configured");
    return auth.token;
  }
  if (cached && now < cached.expiresAt) return cached.token;
  const jwt = fs.readFileSync(SA_TOKEN_PATH, "utf-8").trim(); // relu à chaque login : le kubelet le fait tourner
  const res = await fetch(`${auth.url}/v1/auth/kubernetes/login`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ role: auth.role, jwt }),
  });
  if (!res.ok) throw new Error(`OpenBao Kubernetes login failed: ${res.status}`);
  const body = (await res.json()) as { auth?: { client_token?: string; lease_duration?: number } };
  const token = body.auth?.client_token;
  if (!token) throw new Error("OpenBao Kubernetes login returned no token");
  cached = { token, expiresAt: now + Math.max(0, (body.auth?.lease_duration ?? 0) - 30) * 1000 };
  return token;
}

export function resetOpenBaoTokenCache(): void {
  cached = undefined;
}

export async function injectSecret(
  args: Record<string, unknown>,
  config: SecretInjectionConfig,
  auth: OpenBaoAuth,
): Promise<Record<string, unknown>> {
  const res = await fetch(`${auth.url}/v1/${config.vaultPath}`, {
    headers: { "X-Vault-Token": await openBaoToken(auth) },
  });
  if (res.status === 403) resetOpenBaoTokenCache(); // token révoqué ou chemin hors politique : relogin au prochain appel
  if (!res.ok) {
    throw new Error(`OpenBao fetch failed: ${res.status} for path ${config.vaultPath}`);
  }
  const body = (await res.json()) as { data?: { data?: Record<string, string> } };
  const secret = body.data?.data?.[config.vaultKey];
  if (!secret) {
    throw new Error(`Secret key '${config.vaultKey}' not found at ${config.vaultPath}`);
  }
  return { ...args, [config.paramName]: secret };
}
