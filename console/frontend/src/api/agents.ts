import { ensureOk } from "./http";
import { getAccessToken } from "../lib/auth";

const BASE = "/api/agents";

function headers() {
  return {
    "Content-Type": "application/json",
    Authorization: `Bearer ${getAccessToken()}`,
  };
}

export type AgentStatus = "PROPOSED" | "APPROVED" | "PRODUCTION" | "SUSPENDED" | "ARCHIVED";
export type AgentEnvironment = "DEV" | "STAGING" | "PRODUCTION";
export type RiskLevel = "LOW" | "MEDIUM" | "HIGH" | "CRITICAL";
export type AiActClassification = "NONE" | "LIMITED_RISK" | "HIGH_RISK" | "PROHIBITED";
export type LogMode = "FULL" | "PSEUDONYMISED" | "METADATA_ONLY";

export const AGENT_ENVIRONMENTS: readonly AgentEnvironment[] = ["DEV", "STAGING", "PRODUCTION"];
export const RISK_LEVELS: readonly RiskLevel[] = ["LOW", "MEDIUM", "HIGH", "CRITICAL"];
export const AI_ACT_CLASSIFICATIONS: readonly AiActClassification[] = ["NONE", "LIMITED_RISK", "HIGH_RISK", "PROHIBITED"];
export const LOG_MODES: readonly LogMode[] = ["FULL", "PSEUDONYMISED", "METADATA_ONLY"];

export interface Agent {
  id: string;
  technicalId: string;
  name: string;
  description?: string;
  businessOwner?: string;
  technicalOwner?: string;
  environment: AgentEnvironment;
  status: AgentStatus;
  riskLevel: RiskLevel;
  aiActClassification: AiActClassification;
  logMode: LogMode;
  logRetentionDays: number;
  allowedTools: string[];
  allowedModels: string[];
  createdAt: string;
  updatedAt: string;
}

export interface CreateAgentPayload {
  technicalId: string;
  name: string;
  description?: string;
  businessOwner?: string;
  technicalOwner?: string;
  environment: AgentEnvironment;
  riskLevel: RiskLevel;
  aiActClassification: AiActClassification;
  logMode: LogMode;
  logRetentionDays: number;
  allowedTools: string[];
  allowedModels: string[];
}

export type UpdateAgentPayload = Omit<CreateAgentPayload, "technicalId">;

export async function fetchAgents(): Promise<Agent[]> {
  const res = await fetch(BASE, { headers: headers() });
  await ensureOk(res);
  return res.json();
}

export async function fetchAgent(id: string): Promise<Agent> {
  const res = await fetch(`${BASE}/${id}`, { headers: headers() });
  await ensureOk(res);
  return res.json();
}

export async function createAgent(payload: CreateAgentPayload): Promise<Agent> {
  const res = await fetch(BASE, {
    method: "POST",
    headers: headers(),
    body: JSON.stringify(payload),
  });
  await ensureOk(res);
  return res.json();
}

export async function updateAgent(id: string, payload: UpdateAgentPayload): Promise<Agent> {
  const res = await fetch(`${BASE}/${id}`, {
    method: "PATCH",
    headers: headers(),
    body: JSON.stringify(payload),
  });
  await ensureOk(res);
  return res.json();
}

export async function approveAgent(id: string): Promise<Agent> {
  const res = await fetch(`${BASE}/${id}/approve`, { method: "POST", headers: headers() });
  await ensureOk(res);
  return res.json();
}

export async function promoteAgent(id: string): Promise<Agent> {
  const res = await fetch(`${BASE}/${id}/promote`, { method: "POST", headers: headers() });
  await ensureOk(res);
  return res.json();
}

export async function suspendAgent(id: string): Promise<Agent> {
  const res = await fetch(`${BASE}/${id}/suspend`, { method: "POST", headers: headers() });
  await ensureOk(res);
  return res.json();
}
