import { test } from "node:test";
import assert from "node:assert/strict";
import fs from "fs";
import os from "os";
import path from "path";

const saToken = path.join(fs.mkdtempSync(path.join(os.tmpdir(), "sa-")), "token");
fs.writeFileSync(saToken, "k8s-jwt\n");
process.env.SA_TOKEN_PATH = saToken;
const { openBaoToken, injectSecret, resetOpenBaoTokenCache } = await import("./secrets.js");

function mockFetch(handler: (url: string, init?: RequestInit) => Response) {
  const calls: { url: string; init?: RequestInit }[] = [];
  globalThis.fetch = (async (url: string, init?: RequestInit) => {
    calls.push({ url, init });
    return handler(url, init);
  }) as typeof fetch;
  return calls;
}
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status });

test("Kubernetes login sends the service account JWT and caches the token until expiry", async () => {
  resetOpenBaoTokenCache();
  const calls = mockFetch(() => json({ auth: { client_token: "t1", lease_duration: 3600 } }));
  const auth = { url: "http://bao", role: "mcp-gateway" };
  assert.equal(await openBaoToken(auth, 0), "t1");
  assert.equal(await openBaoToken(auth, 3_000_000), "t1");
  assert.equal(calls.length, 1);
  assert.equal(calls[0].url, "http://bao/v1/auth/kubernetes/login");
  assert.deepEqual(JSON.parse(String(calls[0].init?.body)), { role: "mcp-gateway", jwt: "k8s-jwt" });
  await openBaoToken(auth, 3_580_000); // moins de 30 s avant expiration : nouveau login
  assert.equal(calls.length, 2);
});

test("no role and no token: refuse (fail closed)", async () => {
  await assert.rejects(openBaoToken({ url: "http://bao" }), /neither openBaoRole nor openBaoToken/);
});

test("403 on read fails the injection and forces a new login", async () => {
  resetOpenBaoTokenCache();
  const calls = mockFetch((url) =>
    url.endsWith("/login") ? json({ auth: { client_token: "t", lease_duration: 3600 } }) : json({}, 403));
  const cfg = { vaultPath: "secret/data/other", vaultKey: "k", paramName: "p" };
  const auth = { url: "http://bao", role: "mcp-gateway" };
  await assert.rejects(injectSecret({}, cfg, auth), /403/);
  await assert.rejects(injectSecret({}, cfg, auth), /403/);
  assert.equal(calls.filter((c) => c.url.endsWith("/login")).length, 2);
});
