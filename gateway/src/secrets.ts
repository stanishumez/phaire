export interface SecretInjectionConfig {
  vaultPath: string;  // e.g. "secret/data/mock-db"
  paramName: string;  // argument name injected in the tool call
  vaultKey: string;   // key inside the KV secret
}

export async function injectSecret(
  args: Record<string, unknown>,
  config: SecretInjectionConfig,
  openBaoUrl: string,
  openBaoToken: string,
): Promise<Record<string, unknown>> {
  const res = await fetch(`${openBaoUrl}/v1/${config.vaultPath}`, {
    headers: { "X-Vault-Token": openBaoToken },
  });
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
