import pino from "pino";

export const logger = pino({
  level: process.env.LOG_LEVEL ?? "info",
  base: { service: "mcp-gateway" },
});

export type AuditDecision = "allowed" | "denied" | "error";

export function auditToolCall(opts: {
  identity: { namespace: string; serviceAccount: string };
  tool: string;
  decision: AuditDecision;
  reason?: string;
  durationMs?: number;
}): void {
  logger.info(
    {
      event: "tool_call",
      agent: `${opts.identity.namespace}/${opts.identity.serviceAccount}`,
      tool: opts.tool,
      decision: opts.decision,
      reason: opts.reason,
      durationMs: opts.durationMs,
    },
    `tool_call ${opts.decision}: ${opts.tool}`,
  );
}
