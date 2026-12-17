import fs from "fs";
import type { SecretInjectionConfig } from "./secrets.js";

/** Outil tel que le gateway l'applique — issu du registre console (ADR-012). */
export interface ToolConfig {
  name: string;
  description: string;
  inputSchema: Record<string, unknown>;
  upstream: string;
  secretInjection?: SecretInjectionConfig;
  hitlByDefault: boolean;
  mcpServer?: string;
  category?: string;
  riskLevel?: string;
}

/** Format historique de config.json — utilisé uniquement sans consoleUrl (dev local). */
export interface LegacyToolConfig {
  name: string;
  description: string;
  inputSchema: Record<string, unknown>;
  upstream: string;
  secretInjection?: SecretInjectionConfig;
  hitlRequired?: boolean;
}

export interface GatewayConfig {
  opaUrl: string;
  openBaoUrl: string;
  /** Rôle d'auth Kubernetes OpenBao (ADR-017). Prioritaire sur openBaoToken. */
  openBaoRole?: string;
  /** Token statique : développement local hors Kubernetes uniquement. */
  openBaoToken?: string;
  consoleUrl?: string;
  tools?: LegacyToolConfig[];
}

export function loadConfig(): GatewayConfig {
  const path = process.env.CONFIG_PATH ?? "/etc/gateway/config.json";
  return JSON.parse(fs.readFileSync(path, "utf-8")) as GatewayConfig;
}
