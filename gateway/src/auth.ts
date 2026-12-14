export interface AgentIdentity {
  namespace: string;
  serviceAccount: string;
  // Enriched from the agent catalogue after JWT extraction
  agentId?: string;
  agentStatus?: string;
  environment?: string;
  riskLevel?: string;
  allowedTools?: string[];
}

const SERVICE_TOKEN_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/**
 * Decode a Kubernetes ServiceAccount JWT without signature verification.
 * Intra-cluster traffic is already protected by NetworkPolicy — full
 * TokenReview verification is a Phase 1 hardening item.
 */
export function extractIdentity(authHeader: string | undefined): AgentIdentity | null {
  if (!authHeader?.startsWith("Bearer ")) return null;
  const token = authHeader.slice(7);
  try {
    const payload = JSON.parse(
      Buffer.from(token.split(".")[1], "base64url").toString("utf8"),
    );
    // sub format: "system:serviceaccount:<namespace>:<name>"
    const parts = (payload.sub as string).split(":");
    if (parts.length !== 4 || parts[0] !== "system" || parts[1] !== "serviceaccount") {
      return null;
    }
    return { namespace: parts[2], serviceAccount: parts[3] };
  } catch {
    return null;
  }
}

/** Return the UUID service token if the header carries one (n8n agent auth). */
export function extractServiceToken(authHeader: string | undefined): string | null {
  if (!authHeader?.startsWith("Bearer ")) return null;
  const token = authHeader.slice(7);
  return SERVICE_TOKEN_RE.test(token) ? token : null;
}
