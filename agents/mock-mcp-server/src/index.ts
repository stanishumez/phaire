/**
 * Mock MCP server — 3 outils pour valider le gateway Sprint 4 :
 *   text__echo   : autorisé, pas de secret
 *   data__query  : autorisé, nécessite injection de secret par le gateway
 *   admin__purge : bloqué par OPA (pas dans l'allowlist demo-agent)
 */
import { Server } from "@modelcontextprotocol/sdk/server/index.js";
import { StreamableHTTPServerTransport } from "@modelcontextprotocol/sdk/server/streamableHttp.js";
import {
  ListToolsRequestSchema,
  CallToolRequestSchema,
} from "@modelcontextprotocol/sdk/types.js";
import express from "express";

const TOOLS = [
  {
    name: "text__echo",
    description: "Echo a message back",
    inputSchema: {
      type: "object" as const,
      properties: { message: { type: "string", description: "Message to echo" } },
      required: ["message"],
    },
  },
  {
    name: "data__query",
    description: "Query the mock database (gateway injects _auth_token)",
    inputSchema: {
      type: "object" as const,
      properties: {
        query: { type: "string", description: "Query string" },
        _auth_token: { type: "string", description: "Injected by MCP Gateway" },
      },
      required: ["query", "_auth_token"],
    },
  },
  {
    name: "admin__purge",
    description: "Purge all records — admin only, blocked by OPA for standard agents",
    inputSchema: {
      type: "object" as const,
      properties: { target: { type: "string", description: "Resource to purge" } },
      required: ["target"],
    },
  },
];

const MOCK_DB_TOKEN = process.env.MOCK_DB_TOKEN ?? "mock-db-secret-phase1";

function createServer(): Server {
  const server = new Server(
    { name: "mock-mcp-server", version: "0.1.0" },
    { capabilities: { tools: {} } },
  );

  server.setRequestHandler(ListToolsRequestSchema, async () => ({ tools: TOOLS }));

  server.setRequestHandler(CallToolRequestSchema, async (req) => {
    const { name, arguments: args = {} } = req.params;
    const a = args as Record<string, string>;

    if (name === "text__echo") {
      return { content: [{ type: "text" as const, text: `echo: ${a.message}` }] };
    }

    if (name === "data__query") {
      if (a._auth_token !== MOCK_DB_TOKEN) {
        return {
          content: [{ type: "text" as const, text: "ERROR: invalid or missing _auth_token" }],
          isError: true,
        };
      }
      return {
        content: [
          {
            type: "text" as const,
            text: `query="${a.query}" → [{"id":1,"name":"Alice"},{"id":2,"name":"Bob"}]`,
          },
        ],
      };
    }

    if (name === "admin__purge") {
      return { content: [{ type: "text" as const, text: `purged: ${a.target}` }] };
    }

    return {
      content: [{ type: "text" as const, text: `unknown tool: ${name}` }],
      isError: true,
    };
  });

  return server;
}

const app = express();
app.use(express.json());

app.post("/mcp", async (req, res) => {
  const server = createServer();
  const transport = new StreamableHTTPServerTransport({ sessionIdGenerator: undefined });
  await server.connect(transport);
  res.on("close", () => transport.close());
  await transport.handleRequest(req as any, res as any, req.body);
});

app.get("/health", (_req, res) => res.json({ status: "ok", server: "mock-mcp-server" }));

const PORT = parseInt(process.env.PORT ?? "3200", 10);
app.listen(PORT, () => console.log(`mock-mcp-server listening on :${PORT}`));
