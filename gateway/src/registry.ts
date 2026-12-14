import type { GatewayConfig, ToolConfig } from "./config.js";
import { logger } from "./audit.js";

/**
 * Registre d'outils — source de vérité : la console (ADR-012).
 * Rafraîchi en tâche de fond ; au-delà de maxStaleMs sans rafraîchissement réussi,
 * plus aucun outil n'est servi (fail closed).
 */

interface RegistryToolDto {
  name: string;
  mcpServer: string;
  upstreamUrl: string;
  description: string | null;
  category: string;
  riskLevel: string;
  hitlByDefault: boolean;
  inputSchema: string | null;
  secretInjection: { vaultPath: string; vaultKey: string; paramName: string } | null;
}

interface RegistryDto {
  version: string;
  tools: RegistryToolDto[];
}

export interface Snapshot {
  tools: ToolConfig[];
  etag: string | null;
  fetchedAt: number;
}

export interface ToolRegistry {
  /** Outils courants, ou null si le registre est absent ou périmé. */
  tools(): ToolConfig[] | null;
}

const EMPTY_SCHEMA: Record<string, unknown> = { type: "object", properties: {} };

function parseSchema(raw: string | null, toolName: string): Record<string, unknown> {
  if (!raw) return EMPTY_SCHEMA;
  try {
    const parsed: unknown = JSON.parse(raw);
    if (parsed && typeof parsed === "object" && !Array.isArray(parsed)) {
      return parsed as Record<string, unknown>;
    }
  } catch {
    // fall through
  }
  logger.warn({ tool: toolName }, "invalid inputSchema in registry — exposing empty schema");
  return EMPTY_SCHEMA;
}

export function toToolConfig(dto: RegistryToolDto): ToolConfig {
  return {
    name: dto.name,
    description: dto.description ?? "",
    inputSchema: parseSchema(dto.inputSchema, dto.name),
    upstream: dto.upstreamUrl,
    secretInjection: dto.secretInjection ?? undefined,
    hitlByDefault: dto.hitlByDefault,
    mcpServer: dto.mcpServer,
    category: dto.category,
    riskLevel: dto.riskLevel,
  };
}

export function currentTools(
  snapshot: Snapshot | null,
  now: number,
  maxStaleMs: number,
): ToolConfig[] | null {
  if (!snapshot) return null;
  if (now - snapshot.fetchedAt > maxStaleMs) return null;
  return snapshot.tools;
}

export function startToolRegistry(
  config: GatewayConfig,
  onChange: (tools: ToolConfig[]) => void = () => {},
): ToolRegistry {
  // Dev local sans console : config.json statique (non supporté en Phase 1)
  if (!config.consoleUrl) {
    const tools: ToolConfig[] = (config.tools ?? []).map((t) => ({
      name: t.name,
      description: t.description,
      inputSchema: t.inputSchema,
      upstream: t.upstream,
      secretInjection: t.secretInjection,
      hitlByDefault: t.hitlRequired ?? false,
    }));
    logger.warn("no consoleUrl — using static tools from config.json (dev only)");
    return { tools: () => tools };
  }

  const url = `${config.consoleUrl}/api/gateway/tool-registry`;
  const refreshMs = Number(process.env.TOOL_REGISTRY_REFRESH_SECONDS ?? 5) * 1_000;
  const maxStaleMs = Number(process.env.TOOL_REGISTRY_MAX_STALENESS_SECONDS ?? 60) * 1_000;
  let snapshot: Snapshot | null = null;
  let staleLogged = false;

  async function refresh(): Promise<void> {
    try {
      const res = await fetch(url, {
        headers: snapshot?.etag ? { "If-None-Match": snapshot.etag } : {},
        signal: AbortSignal.timeout(Math.min(refreshMs, 3_000)),
      });
      if (res.status === 304 && snapshot) {
        snapshot.fetchedAt = Date.now();
      } else if (res.ok) {
        const body = (await res.json()) as RegistryDto;
        const tools = body.tools.map(toToolConfig);
        const changed = body.version !== snapshot?.etag?.replaceAll('"', "");
        snapshot = { tools, etag: res.headers.get("etag"), fetchedAt: Date.now() };
        if (changed) {
          logger.info({ version: body.version, tools: tools.length }, "tool registry updated");
          onChange(tools);
        }
      } else {
        logger.error({ status: res.status }, "tool registry refresh failed");
        return;
      }
      staleLogged = false;
    } catch (err) {
      logger.error({ err: String(err) }, "tool registry refresh failed");
    }
  }

  void refresh();
  setInterval(() => void refresh(), refreshMs);

  return {
    tools() {
      const tools = currentTools(snapshot, Date.now(), maxStaleMs);
      if (!tools && snapshot && !staleLogged) {
        logger.error({ maxStaleMs }, "tool registry stale — refusing all tool calls");
        staleLogged = true;
      }
      return tools;
    },
  };
}
