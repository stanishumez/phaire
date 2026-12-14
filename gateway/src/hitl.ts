import type { AgentIdentity } from "./auth.js";

export interface HitlClientConfig {
  consoleUrl: string;
  pollIntervalMs?: number;
  timeoutMs?: number;
}

type HitlStatus = "PENDING" | "APPROVED" | "REJECTED" | "EXPIRED";

interface HitlResponse {
  id: string;
  status: HitlStatus;
  decidedBy?: string;
  decidedAt?: string;
  rejectReason?: string;
}

export interface HitlDecision {
  approved: boolean;
  reason?: string;
  decidedBy?: string;
  decidedAt?: string;
}

export async function submitAndAwaitHitl(
  identity: AgentIdentity,
  toolName: string,
  args: Record<string, unknown>,
  cfg: HitlClientConfig,
): Promise<HitlDecision> {
  const { consoleUrl, pollIntervalMs = 3_000, timeoutMs = 14 * 60 * 1_000 } = cfg;

  const submitRes = await fetch(`${consoleUrl}/api/hitl/requests`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      agentNamespace: identity.namespace,
      agentServiceAccount: identity.serviceAccount,
      toolName,
      argumentsJson: JSON.stringify(args),
      agentId: identity.agentId ?? null,
      environment: identity.environment ?? null,
      riskLevel: identity.riskLevel ?? null,
    }),
  });

  if (!submitRes.ok) {
    throw new Error(`HITL submit failed: HTTP ${submitRes.status}`);
  }

  const { id } = (await submitRes.json()) as HitlResponse;
  const deadline = Date.now() + timeoutMs;

  while (Date.now() < deadline) {
    await sleep(pollIntervalMs);

    const pollRes = await fetch(`${consoleUrl}/api/hitl/requests/${id}`);
    if (!pollRes.ok) continue; // transient error — keep polling

    const hitl = (await pollRes.json()) as HitlResponse;

    if (hitl.status === "APPROVED")
      return { approved: true, decidedBy: hitl.decidedBy, decidedAt: hitl.decidedAt };
    if (hitl.status === "REJECTED")
      return {
        approved: false,
        reason: hitl.rejectReason ?? "Rejected by operator",
        decidedBy: hitl.decidedBy,
        decidedAt: hitl.decidedAt,
      };
    if (hitl.status === "EXPIRED")
      return { approved: false, reason: "HITL request expired (no decision within TTL)" };
    // PENDING: keep polling
  }

  return { approved: false, reason: "HITL polling timeout" };
}

function sleep(ms: number): Promise<void> {
  return new Promise((resolve) => setTimeout(resolve, ms));
}
