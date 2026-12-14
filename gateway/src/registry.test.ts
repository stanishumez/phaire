import { test } from "node:test";
import assert from "node:assert/strict";
import { currentTools, toToolConfig, type Snapshot } from "./registry.js";
import { parseDecision } from "./policy.js";

const tool = toToolConfig({
  name: "data__query",
  mcpServer: "mock",
  upstreamUrl: "http://up/mcp",
  description: null,
  category: "READ",
  riskLevel: "LOW",
  hitlByDefault: true,
  inputSchema: "not json",
  secretInjection: { vaultPath: "secret/data/db", vaultKey: "token", paramName: "_auth_token" },
});

test("registry DTO maps to ToolConfig, invalid schema falls back to empty object", () => {
  assert.equal(tool.upstream, "http://up/mcp");
  assert.equal(tool.hitlByDefault, true);
  assert.deepEqual(tool.inputSchema, { type: "object", properties: {} });
  assert.equal(tool.secretInjection?.paramName, "_auth_token");
});

test("snapshot is served until max staleness, then fail closed", () => {
  const snap: Snapshot = { tools: [tool], etag: null, fetchedAt: 1_000 };
  assert.equal(currentTools(null, 1_000, 60_000), null);
  assert.deepEqual(currentTools(snap, 61_000, 60_000), [tool]);
  assert.equal(currentTools(snap, 61_001, 60_000), null);
});

test("OPA decision parsing is fail closed", () => {
  assert.equal(parseDecision(undefined).allow, false);
  assert.equal(parseDecision({ allow: "true" }).allow, false);
  assert.deepEqual(parseDecision({ allow: true, require_hitl: true, reasons: ["x"] }), {
    allow: true,
    requireHitl: true,
    reasons: ["x"],
  });
});
