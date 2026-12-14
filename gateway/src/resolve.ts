import type { AgentIdentity } from "./auth.js";
import { logger } from "./audit.js";

/** n8n agent resolved by its service token (UUID stored in the agents table). */
export async function enrichIdentityByServiceToken(
  serviceToken: string,
  consoleUrl: string,
): Promise<AgentIdentity | null> {
  try {
    const res = await fetch(
      `${consoleUrl}/api/agents/resolve-token/${encodeURIComponent(serviceToken)}`,
    );
    if (res.status === 404) {
      logger.warn({ serviceToken }, "service token not found in catalogue");
      return null;
    }
    if (!res.ok) {
      logger.error({ status: res.status }, "service token resolve error");
      return null;
    }
    const agent = (await res.json()) as AgentResolveResponse;
    const identity: AgentIdentity = {
      namespace: "n8n",
      serviceAccount: agent.technicalId,
      agentId: agent.agentId,
      agentStatus: agent.status,
      environment: agent.environment,
      riskLevel: agent.riskLevel,
      allowedTools: agent.allowedTools,
    };
    return identity;
  } catch (err) {
    logger.error({ err }, "service token resolve fetch failed");
    return null;
  }
}

interface AgentResolveResponse {
  agentId: string;
  technicalId: string;
  environment: string;
  status: string;
  riskLevel: string;
  allowedTools: string[];
  allowedModels: string[];
}

/**
 * Enrich an identity by resolving the agent entry from the console catalogue.
 * Returns false if the agent is not found or the console is unavailable (fail closed).
 */
export async function enrichIdentity(
  identity: AgentIdentity,
  consoleUrl: string,
): Promise<boolean> {
  try {
    const res = await fetch(
      `${consoleUrl}/api/agents/resolve/${encodeURIComponent(identity.serviceAccount)}`,
    );
    if (res.status === 404) {
      logger.warn({ serviceAccount: identity.serviceAccount }, "agent not found in catalogue");
      return false;
    }
    if (!res.ok) {
      logger.error({ status: res.status }, "agent resolve error");
      return false;
    }
    const agent = (await res.json()) as AgentResolveResponse;
    identity.agentId = agent.agentId;
    identity.agentStatus = agent.status;
    identity.environment = agent.environment;
    identity.riskLevel = agent.riskLevel;
    identity.allowedTools = agent.allowedTools;
    return true;
  } catch (err) {
    logger.error({ err }, "agent resolve fetch failed");
    return false;
  }
}
