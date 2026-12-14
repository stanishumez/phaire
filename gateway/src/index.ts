import express from "express";
import { StreamableHTTPServerTransport } from "@modelcontextprotocol/sdk/server/streamableHttp.js";
import { loadConfig } from "./config.js";
import { extractIdentity, extractServiceToken } from "./auth.js";
import { enrichIdentity, enrichIdentityByServiceToken } from "./resolve.js";
import { createGatewayServer } from "./gateway.js";
import { startToolRegistry } from "./registry.js";
import { closeUnusedClients } from "./upstream.js";
import { logger } from "./audit.js";

const config = loadConfig();
const registry = startToolRegistry(config, (tools) =>
  closeUnusedClients(new Set(tools.map((t) => t.upstream))),
);
const app = express();
app.use(express.json());

app.post("/mcp", async (req, res) => {
  const authHeader = req.headers.authorization;

  // Path A — Kubernetes ServiceAccount JWT (k8s agents)
  let identity = extractIdentity(authHeader);
  if (identity) {
    if (config.consoleUrl) {
      const resolved = await enrichIdentity(identity, config.consoleUrl);
      if (!resolved) {
        res.status(403).json({ error: `Agent '${identity.serviceAccount}' not registered in the catalogue` });
        return;
      }
    }
  }

  // Path B — n8n service token (UUID)
  if (!identity && config.consoleUrl) {
    const serviceToken = extractServiceToken(authHeader);
    if (serviceToken) {
      identity = await enrichIdentityByServiceToken(serviceToken, config.consoleUrl);
      if (!identity) {
        res.status(403).json({ error: "Service token not registered in the catalogue" });
        return;
      }
    }
  }

  if (!identity) {
    res.status(401).json({ error: "Missing or invalid Authorization: Bearer <k8s-jwt | service-token>" });
    return;
  }

  logger.debug(
    { agent: `${identity.namespace}/${identity.serviceAccount}`, agentId: identity.agentId },
    "mcp request",
  );

  const server = createGatewayServer(identity, config, registry);
  const transport = new StreamableHTTPServerTransport({ sessionIdGenerator: undefined });
  await server.connect(transport);
  res.on("close", () => transport.close());
  await transport.handleRequest(req as any, res as any, req.body);
});

app.get("/health", (_req, res) => res.json({ status: "ok", service: "mcp-gateway" }));

// Readiness : registre d'outils chargé et non périmé (ADR-012)
app.get("/ready", (_req, res) => {
  const ready = registry.tools() !== null;
  res.status(ready ? 200 : 503).json({ ready, service: "mcp-gateway" });
});

const PORT = parseInt(process.env.PORT ?? "3100", 10);
app.listen(PORT, () => logger.info(`mcp-gateway listening on :${PORT}`));
