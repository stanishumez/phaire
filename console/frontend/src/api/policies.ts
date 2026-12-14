import { ensureOk } from "./http";
import { getAccessToken } from "../lib/auth";

function authHeaders(): Record<string, string> {
  const token = getAccessToken();
  return token ? { Authorization: `Bearer ${token}` } : {};
}

export interface PolicySummary {
  id: string;
  label: string;
  updatedAt: string;
  updatedBy: string | null;
}

export interface PolicyDetail extends PolicySummary {
  content: string;
}

export async function listPolicies(): Promise<PolicySummary[]> {
  const res = await fetch("/api/policies", { headers: authHeaders() });
  await ensureOk(res);
  return res.json();
}

export async function getPolicy(id: string): Promise<PolicyDetail> {
  const res = await fetch(`/api/policies/${id}`, { headers: authHeaders() });
  await ensureOk(res);
  return res.json();
}

export async function savePolicy(id: string, content: string): Promise<PolicyDetail> {
  const res = await fetch(`/api/policies/${id}`, {
    method: "PUT",
    headers: { ...authHeaders(), "Content-Type": "application/json" },
    body: JSON.stringify({ content }),
  });
  await ensureOk(res);
  return res.json();
}
