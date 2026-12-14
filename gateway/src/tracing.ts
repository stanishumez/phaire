import Langfuse from "langfuse";
import type { AgentIdentity } from "./auth.js";

let _lf: Langfuse | null = null;

export function getLangfuse(): Langfuse | null {
  if (_lf !== null) return _lf;
  const publicKey = process.env.LANGFUSE_PUBLIC_KEY;
  const secretKey = process.env.LANGFUSE_SECRET_KEY;
  if (!publicKey || !secretKey) return null;
  _lf = new Langfuse({
    publicKey,
    secretKey,
    baseUrl: process.env.LANGFUSE_BASE_URL ?? "http://localhost:3000",
    flushInterval: 5_000,
  });
  return _lf;
}

export function startToolTrace(
  identity: AgentIdentity,
  toolName: string,
  input: Record<string, unknown>,
) {
  const lf = getLangfuse();
  if (!lf) return null;
  return lf.trace({
    name: `tool:${toolName}`,
    userId: `${identity.namespace}/${identity.serviceAccount}`,
    input,
    metadata: { namespace: identity.namespace, serviceAccount: identity.serviceAccount },
    tags: ["mcp-gateway", toolName],
  });
}
