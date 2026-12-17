import { Server } from "@modelcontextprotocol/sdk/server/index.js";
import {
  ListToolsRequestSchema,
  CallToolRequestSchema,
} from "@modelcontextprotocol/sdk/types.js";
import type { AgentIdentity } from "./auth.js";
import { decide, visibleTools } from "./policy.js";
import { injectSecret } from "./secrets.js";
import { callUpstreamTool } from "./upstream.js";
import { auditToolCall } from "./audit.js";
import type { GatewayConfig } from "./config.js";
import type { ToolRegistry } from "./registry.js";
import { submitAndAwaitHitl } from "./hitl.js";
import { startToolTrace } from "./tracing.js";

/**
 * Create one MCP Server instance per incoming request.
 * The agent identity is captured in the closure so every handler
 * can check policy and inject secrets against the right principal.
 */
export function createGatewayServer(
  identity: AgentIdentity,
  config: GatewayConfig,
  registry: ToolRegistry,
): Server {
  const server = new Server(
    { name: "mcp-gateway", version: "0.1.0" },
    { capabilities: { tools: {} } },
  );

  // ── tools/list — return only OPA-allowed tools, strip injected params ──────

  server.setRequestHandler(ListToolsRequestSchema, async () => {
    const tools = registry.tools() ?? []; // registre périmé → aucun outil (ADR-012)
    const allowed = await visibleTools(identity, tools.map((t) => t.name), config.opaUrl);
    const visible = [];

    for (const tool of tools) {
      if (!allowed.has(tool.name)) continue;

      // Strip gateway-injected parameters from the schema exposed to the agent
      const schema = structuredClone(tool.inputSchema) as {
        properties?: Record<string, unknown>;
        required?: string[];
      };
      if (tool.secretInjection) {
        const injectedParam = tool.secretInjection.paramName;
        delete schema.properties?.[injectedParam];
        if (Array.isArray(schema.required)) {
          schema.required = schema.required.filter((k) => k !== injectedParam);
        }
      }

      visible.push({ name: tool.name, description: tool.description, inputSchema: schema });
    }

    return { tools: visible };
  });

  // ── tools/call — OPA check → HITL → secret injection → upstream ────────────

  server.setRequestHandler(CallToolRequestSchema, async (req) => {
    const { name: toolName, arguments: rawArgs = {} } = req.params;
    const t0 = Date.now();

    const tools = registry.tools();
    if (!tools) {
      auditToolCall({ identity, tool: toolName, decision: "error", reason: "tool registry stale" });
      startToolTrace(identity, toolName, rawArgs as Record<string, unknown>)
        ?.span({ name: "registry-stale", level: "ERROR" })
        .end();
      return {
        content: [{ type: "text" as const, text: "Tool registry unavailable — tool calls are refused" }],
        isError: true,
      };
    }

    // Absent du registre = désactivé, supprimé ou non routable → refus
    const toolConfig = tools.find((t) => t.name === toolName);
    if (!toolConfig) {
      auditToolCall({ identity, tool: toolName, decision: "error", reason: "tool not registered" });
      return {
        content: [{ type: "text" as const, text: `Unknown tool: ${toolName}` }],
        isError: true,
      };
    }

    const trace = startToolTrace(identity, toolName, rawArgs as Record<string, unknown>);

    // 1. OPA policy decision
    const opaSpan = trace?.span({ name: "opa-check", input: { tool: toolName } });
    const decision = await decide(identity, toolConfig, config.opaUrl);
    opaSpan?.end({ output: decision, level: decision.allow ? "DEFAULT" : "WARNING" });

    if (!decision.allow) {
      const reason = `OPA: ${decision.reasons.join("; ") || "denied"}`;
      auditToolCall({ identity, tool: toolName, decision: "denied", reason });
      trace?.update({ output: { decision: "denied", reason } });
      return {
        content: [
          {
            type: "text" as const,
            text: `Tool '${toolName}' is not allowed for ${identity.namespace}/${identity.serviceAccount}`,
          },
        ],
        isError: true,
      };
    }

    // 2. HITL validation (if required by OPA)
    if (decision.requireHitl && !config.consoleUrl) {
      // fail closed : pas de console pour valider → refus
      auditToolCall({ identity, tool: toolName, decision: "denied", reason: "HITL required but no consoleUrl" });
      return {
        content: [{ type: "text" as const, text: `Tool '${toolName}' requires HITL but no console is configured` }],
        isError: true,
      };
    }
    if (decision.requireHitl && config.consoleUrl) {
      const hitlT0 = Date.now();
      const hitlSpan = trace?.span({
        name: "hitl-wait",
        input: { tool: toolName, args: rawArgs },
      });
      let decision;
      try {
        decision = await submitAndAwaitHitl(identity, toolName, rawArgs as Record<string, unknown>, {
          consoleUrl: config.consoleUrl,
        });
      } catch (err) {
        hitlSpan?.end({ output: { error: String(err) }, level: "ERROR" });
        auditToolCall({ identity, tool: toolName, decision: "error", reason: `HITL submit error: ${err}` });
        trace?.update({ output: { decision: "error", reason: String(err) } });
        return {
          content: [{ type: "text" as const, text: `HITL error: ${err}` }],
          isError: true,
        };
      }
      hitlSpan?.end({
        output: {
          approved: decision.approved,
          decidedBy: decision.decidedBy ?? null,
          decidedAt: decision.decidedAt ?? null,
          waitMs: Date.now() - hitlT0,
          ...(decision.reason ? { reason: decision.reason } : {}),
        },
        level: decision.approved ? "DEFAULT" : "WARNING",
      });

      if (!decision.approved) {
        auditToolCall({ identity, tool: toolName, decision: "denied", reason: `HITL: ${decision.reason}` });
        trace?.update({ output: { decision: "denied", reason: `HITL: ${decision.reason}` } });
        return {
          content: [{ type: "text" as const, text: `Tool '${toolName}' blocked by HITL: ${decision.reason}` }],
          isError: true,
        };
      }
      auditToolCall({ identity, tool: toolName, decision: "allowed", reason: "HITL approved" });
    }

    // 3. Secret injection (OpenBao)
    let args = rawArgs as Record<string, unknown>;
    if (toolConfig.secretInjection) {
      const secretSpan = trace?.span({
        name: "secret-injection",
        input: {
          vaultPath: toolConfig.secretInjection.vaultPath,
          paramName: toolConfig.secretInjection.paramName,
        },
      });
      try {
        args = await injectSecret(
          args,
          toolConfig.secretInjection,
          { url: config.openBaoUrl, role: config.openBaoRole, token: config.openBaoToken },
        );
        secretSpan?.end({ output: { injected: toolConfig.secretInjection.paramName } });
      } catch (err) {
        secretSpan?.end({ output: { error: String(err) }, level: "ERROR" });
        auditToolCall({ identity, tool: toolName, decision: "error", reason: String(err) });
        trace?.update({ output: { decision: "error", reason: `Secret injection: ${err}` } });
        return {
          content: [{ type: "text" as const, text: `Secret injection failed: ${err}` }],
          isError: true,
        };
      }
    }

    // 4. Forward to upstream MCP server
    const upstreamSpan = trace?.span({
      name: "upstream-call",
      input: { upstream: toolConfig.upstream, tool: toolName },
    });
    try {
      const result = await callUpstreamTool(toolConfig.upstream, toolName, args);
      const durationMs = Date.now() - t0;
      const content = result.content as Array<{ type: string; text: string }>;
      upstreamSpan?.end({
        output: result.isError ? { error: content[0]?.text } : { content: content[0]?.text },
        level: result.isError ? "WARNING" : "DEFAULT",
      });
      auditToolCall({ identity, tool: toolName, decision: "allowed", durationMs });
      trace?.update({ output: content[0]?.text });
      return result;
    } catch (err) {
      upstreamSpan?.end({ output: { error: String(err) }, level: "ERROR" });
      auditToolCall({ identity, tool: toolName, decision: "error", reason: String(err) });
      trace?.update({ output: { decision: "error", reason: String(err) } });
      return {
        content: [{ type: "text" as const, text: `Upstream error: ${err}` }],
        isError: true,
      };
    }
  });

  return server;
}
