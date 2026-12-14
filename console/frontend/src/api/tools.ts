import { ensureOk } from "./http";
import { getAccessToken } from "../lib/auth";
import type { AgentStatus, RiskLevel } from "./agents";

const BASE = "/api/tools";

function headers() {
  return {
    "Content-Type": "application/json",
    Authorization: `Bearer ${getAccessToken()}`,
  };
}

export type ToolCategory = "READ" | "WRITE" | "DELETE" | "EXTERNAL_CALL" | "ADMIN" | "DATA_EXPORT";

export const TOOL_CATEGORIES: readonly ToolCategory[] = ["READ", "WRITE", "DELETE", "EXTERNAL_CALL", "ADMIN", "DATA_EXPORT"];

/** Routage MCP Gateway (ADR-012) — emplacement du secret, jamais sa valeur. */
export interface GatewayRouting {
  upstreamUrl?: string;
  secretVaultPath?: string;
  secretVaultKey?: string;
  secretParamName?: string;
}

export interface Tool extends GatewayRouting {
  id: string;
  name: string;
  mcpServer: string;
  description?: string;
  category: ToolCategory;
  riskLevel: RiskLevel;
  requiresSecret: boolean;
  hitlByDefault: boolean;
  enabled: boolean;
  inputSchema?: string;
  outputSchema?: string;
  createdAt: string;
  updatedAt: string;
}

export interface CreateToolPayload extends GatewayRouting {
  name: string;
  mcpServer: string;
  description?: string;
  category: ToolCategory;
  riskLevel: RiskLevel;
  requiresSecret: boolean;
  hitlByDefault: boolean;
  inputSchema?: string;
  outputSchema?: string;
}

export type UpdateToolPayload = Omit<CreateToolPayload, "name">;

export interface AgentSummary {
  id: string;
  technicalId: string;
  name: string;
  status: AgentStatus;
}

export async function fetchTools(): Promise<Tool[]> {
  const res = await fetch(BASE, { headers: headers() });
  await ensureOk(res);
  return res.json();
}

export async function fetchTool(id: string): Promise<Tool> {
  const res = await fetch(`${BASE}/${id}`, { headers: headers() });
  await ensureOk(res);
  return res.json();
}

export async function createTool(payload: CreateToolPayload): Promise<Tool> {
  const res = await fetch(BASE, {
    method: "POST",
    headers: headers(),
    body: JSON.stringify(payload),
  });
  await ensureOk(res);
  return res.json();
}

export async function updateTool(id: string, payload: UpdateToolPayload): Promise<Tool> {
  const res = await fetch(`${BASE}/${id}`, {
    method: "PATCH",
    headers: headers(),
    body: JSON.stringify(payload),
  });
  await ensureOk(res);
  return res.json();
}

export async function disableTool(id: string): Promise<Tool> {
  const res = await fetch(`${BASE}/${id}/disable`, { method: "POST", headers: headers() });
  await ensureOk(res);
  return res.json();
}

export async function enableTool(id: string): Promise<Tool> {
  const res = await fetch(`${BASE}/${id}/enable`, { method: "POST", headers: headers() });
  await ensureOk(res);
  return res.json();
}

export async function forceHitlTool(id: string): Promise<Tool> {
  const res = await fetch(`${BASE}/${id}/force-hitl`, { method: "POST", headers: headers() });
  await ensureOk(res);
  return res.json();
}

export async function fetchAgentsForTool(id: string): Promise<AgentSummary[]> {
  const res = await fetch(`${BASE}/${id}/agents`, { headers: headers() });
  await ensureOk(res);
  return res.json();
}

/** Champs vides → undefined, et secret* ignorés si le tool ne nécessite pas de secret. */
export function cleanRouting(p: GatewayRouting & { requiresSecret: boolean }): GatewayRouting {
  const v = (s?: string) => (s && s.trim() ? s.trim() : undefined);
  return {
    upstreamUrl: v(p.upstreamUrl),
    secretVaultPath: p.requiresSecret ? v(p.secretVaultPath) : undefined,
    secretVaultKey: p.requiresSecret ? v(p.secretVaultKey) : undefined,
    secretParamName: p.requiresSecret ? v(p.secretParamName) : undefined,
  };
}
