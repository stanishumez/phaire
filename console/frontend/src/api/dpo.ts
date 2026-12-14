import { ensureOk } from "./http";
import { getAccessToken } from "../lib/auth";
import type { LogMode } from "./agents";

function authHeaders(): Record<string, string> {
  const token = getAccessToken();
  return token ? { Authorization: `Bearer ${token}` } : {};
}

export interface AgentPrivacyEntry {
  id: string;
  name: string;
  technicalId: string;
  logMode: LogMode;
  logRetentionDays: number;
  businessOwner: string | null;
  technicalOwner: string | null;
  hitlCount: number;
}

export interface UserPrivacyEntry {
  id: string;
  username: string;
  displayName: string;
  createdAt: string;
  passkeyCount: number;
}

export interface PasskeyDetail {
  label: string;
  createdAt: string | null;
  lastUsed: string | null;
}

export interface UserExport {
  id: string;
  username: string;
  displayName: string;
  createdAt: string;
  passkeys: PasskeyDetail[];
  exportedAt: string;
}

export interface PurgeAgentResult {
  deletedHitlRequests: number;
}

export interface PurgeUserResult {
  deletedPasskeys: number;
  revokedSessions: boolean;
  anonymized: boolean;
}

export async function listDpoAgents(): Promise<AgentPrivacyEntry[]> {
  const res = await fetch("/api/dpo/agents", { headers: authHeaders() });
  await ensureOk(res);
  return res.json();
}

export async function exportDpoAgent(agentId: string): Promise<void> {
  const res = await fetch(`/api/dpo/agents/${agentId}/export`, { headers: authHeaders() });
  await ensureOk(res);
  const blob = await res.blob();
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = `dpo-agent-${agentId}.csv`;
  a.click();
  URL.revokeObjectURL(url);
}

export async function purgeDpoAgent(agentId: string): Promise<PurgeAgentResult> {
  const res = await fetch(`/api/dpo/agents/${agentId}/purge`, {
    method: "DELETE",
    headers: authHeaders(),
  });
  await ensureOk(res);
  return res.json();
}

export async function listDpoUsers(): Promise<UserPrivacyEntry[]> {
  const res = await fetch("/api/dpo/users", { headers: authHeaders() });
  await ensureOk(res);
  return res.json();
}

export async function exportDpoUser(userId: string): Promise<void> {
  const res = await fetch(`/api/dpo/users/${userId}/export`, { headers: authHeaders() });
  await ensureOk(res);
  const data = await res.json() as UserExport;
  const blob = new Blob([JSON.stringify(data, null, 2)], { type: "application/json" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = `dpo-user-${data.username}-${new Date().toISOString().slice(0, 10)}.json`;
  a.click();
  URL.revokeObjectURL(url);
}

export async function purgeDpoUser(userId: string): Promise<PurgeUserResult> {
  const res = await fetch(`/api/dpo/users/${userId}/purge`, {
    method: "DELETE",
    headers: authHeaders(),
  });
  await ensureOk(res);
  return res.json();
}
