import { ensureOk } from "./http";
import { getAccessToken } from "../lib/auth";
import type { AgentEnvironment, RiskLevel } from "./agents";

const BASE = "/api/hitl/requests";

function headers() {
  return {
    "Content-Type": "application/json",
    Authorization: `Bearer ${getAccessToken()}`,
  };
}

export interface HitlRequest {
  id: string;
  agentNamespace: string;
  agentServiceAccount: string;
  toolName: string;
  argumentsJson: string;
  createdAt: string;
  expiresAt: string;
  status: "PENDING" | "APPROVED" | "REJECTED" | "EXPIRED";
  decidedAt?: string;
  decidedBy?: string;
  rejectReason?: string;
  agentId?: string;
  environment?: AgentEnvironment;
  riskLevel?: RiskLevel;
}

export async function fetchPendingRequests(): Promise<HitlRequest[]> {
  const res = await fetch(BASE, { headers: headers() });
  await ensureOk(res);
  return res.json();
}

export async function approveRequest(id: string): Promise<HitlRequest> {
  const res = await fetch(`${BASE}/${id}/approve`, {
    method: "PATCH",
    headers: headers(),
  });
  await ensureOk(res);
  return res.json();
}

export async function rejectRequest(id: string, reason?: string): Promise<HitlRequest> {
  const res = await fetch(`${BASE}/${id}/reject`, {
    method: "PATCH",
    headers: headers(),
    body: JSON.stringify({ reason }),
  });
  await ensureOk(res);
  return res.json();
}
