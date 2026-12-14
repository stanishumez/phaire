import { Client } from "@modelcontextprotocol/sdk/client/index.js";
import { StreamableHTTPClientTransport } from "@modelcontextprotocol/sdk/client/streamableHttp.js";
import { logger } from "./audit.js";

/**
 * Un client MCP par upstream, réutilisé entre les appels (ADR-012).
 * Timeout par appel : défaut du SDK MCP (60 s).
 */
const clients = new Map<string, Promise<Client>>();

function getClient(url: string): Promise<Client> {
  const existing = clients.get(url);
  if (existing) return existing;

  const pending = (async () => {
    const client = new Client({ name: "mcp-gateway", version: "0.2.0" });
    client.onclose = () => {
      if (clients.get(url) === pending) clients.delete(url);
    };
    await client.connect(new StreamableHTTPClientTransport(new URL(url)));
    return client;
  })();
  clients.set(url, pending);
  pending.catch(() => {
    if (clients.get(url) === pending) clients.delete(url);
  });
  return pending;
}

function drop(url: string): void {
  const pending = clients.get(url);
  clients.delete(url);
  pending?.then((c) => c.close()).catch(() => {});
}

/** Call a tool on an upstream MCP server, reusing its connection. */
export async function callUpstreamTool(
  upstreamUrl: string,
  toolName: string,
  toolArgs: Record<string, unknown>,
) {
  try {
    const client = await getClient(upstreamUrl);
    return await client.callTool({ name: toolName, arguments: toolArgs });
  } catch (err) {
    // ponytail: pas de retry automatique (un outil d'écriture pourrait s'exécuter deux fois) ;
    // la connexion est jetée et l'appel suivant reconnecte.
    drop(upstreamUrl);
    throw err;
  }
}

/** Ferme les connexions des upstreams qui ne figurent plus dans le registre. */
export function closeUnusedClients(activeUpstreams: Set<string>): void {
  for (const url of [...clients.keys()]) {
    if (!activeUpstreams.has(url)) {
      logger.info({ upstream: url }, "closing unused upstream client");
      drop(url);
    }
  }
}
