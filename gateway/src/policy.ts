import type { AgentIdentity } from "./auth.js";
import type { ToolConfig } from "./config.js";
import { logger } from "./audit.js";

export interface PolicyDecision {
  allow: boolean;
  requireHitl: boolean;
  reasons: string[];
}

function agentInput(identity: AgentIdentity): Record<string, unknown> {
  const input: Record<string, unknown> = {
    namespace: identity.namespace,
    service_account: identity.serviceAccount,
  };
  // Include catalogue-resolved context when available
  if (identity.agentId) {
    input.agent_id = identity.agentId;
    input.agent_status = identity.agentStatus;
    input.environment = identity.environment;
    input.risk_level = identity.riskLevel;
    input.allowed_tools = identity.allowedTools ?? [];
  }
  return input;
}

async function queryOpa(opaUrl: string, rule: string, input: Record<string, unknown>): Promise<unknown> {
  const res = await fetch(`${opaUrl}/v1/data/phaire/mcp/${rule}`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ input }),
  });
  if (!res.ok) throw new Error(`OPA ${rule}: HTTP ${res.status}`);
  return ((await res.json()) as { result?: unknown }).result;
}

const deny = (reason: string): PolicyDecision => ({ allow: false, requireHitl: false, reasons: [reason] });

/** Fail closed : toute réponse autre qu'une décision bien formée vaut refus. */
export function parseDecision(result: unknown): PolicyDecision {
  if (!result || typeof result !== "object") {
    return deny("OPA decision undefined — is the ADR-012 mcp policy deployed?");
  }
  const r = result as { allow?: unknown; require_hitl?: unknown; reasons?: unknown };
  if (typeof r.allow !== "boolean") return deny("OPA decision malformed");
  return {
    allow: r.allow,
    requireHitl: r.require_hitl === true,
    reasons: Array.isArray(r.reasons) ? r.reasons.map(String) : [],
  };
}

/** Décision OPA pour un tools/call (ADR-012). */
export async function decide(
  identity: AgentIdentity,
  tool: ToolConfig,
  opaUrl: string,
): Promise<PolicyDecision> {
  const input = {
    ...agentInput(identity),
    tool: tool.name,
    mcp_server: tool.mcpServer,
    tool_category: tool.category,
    tool_risk_level: tool.riskLevel,
    hitl_by_default: tool.hitlByDefault,
  };
  try {
    return parseDecision(await queryOpa(opaUrl, "decision", input));
  } catch (err) {
    logger.error({ err: String(err) }, "OPA decision failed");
    return deny(`OPA unreachable: ${err}`);
  }
}

/** Outils visibles pour tools/list — une seule requête OPA. Erreur → aucun outil. */
export async function visibleTools(
  identity: AgentIdentity,
  toolNames: string[],
  opaUrl: string,
): Promise<Set<string>> {
  try {
    const result = await queryOpa(opaUrl, "visible_tools", { ...agentInput(identity), tools: toolNames });
    return new Set(Array.isArray(result) ? result.map(String) : []);
  } catch (err) {
    logger.error({ err: String(err) }, "OPA visible_tools failed");
    return new Set();
  }
}
