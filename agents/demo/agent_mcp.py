"""
Demo agent MCP — Phase 0 Sprint 5
Flow : lecture JWT K8s → connexion MCP Gateway → tools/list → tools/call × 3
  1. text__echo   : autorisé, réponse directe
  2. data__query  : autorisé, secret injecté par le gateway (agent ne voit pas le token)
  3. admin__purge : OPA ✅ → HITL (bloque jusqu'à décision humaine dans la console)
"""
import asyncio
import os

from mcp import ClientSession
from mcp.client.streamable_http import streamablehttp_client as streamable_http_client

GATEWAY_URL = os.getenv(
    "MCP_GATEWAY_URL",
    "http://mcp-gateway.platform.svc.cluster.local:3100/mcp",
)
JWT_PATH = "/var/run/secrets/kubernetes.io/serviceaccount/token"


def read_jwt() -> str:
    with open(JWT_PATH) as f:
        return f.read().strip()


async def main() -> None:
    # k3s iptables rules take ~1-2s to propagate after pod start
    await asyncio.sleep(2)
    jwt = read_jwt()

    async with streamable_http_client(
        GATEWAY_URL,
        headers={"Authorization": f"Bearer {jwt}"},
        timeout=30,
    ) as (read, write, _):
        async with ClientSession(read, write) as session:
            await session.initialize()

            # ── Découverte des outils filtrés par le gateway ──────────────────
            print("==> tools/list (vue filtrée par OPA) :")
            tools = await session.list_tools()
            for t in tools.tools:
                print(f"    • {t.name} — {t.description}")
            print()

            # ── UC-2 : appel autorisé sans secret ─────────────────────────────
            print("==> text__echo (autorisé) :")
            r = await session.call_tool("text__echo", {"message": "bonjour depuis l'agent"})
            print(f"    {r.content[0].text}")  # type: ignore[union-attr]
            print()

            # ── UC-4 : appel autorisé avec injection de secret ────────────────
            print("==> data__query (autorisé — secret injecté par le gateway) :")
            r = await session.call_tool("data__query", {"query": "SELECT * FROM users LIMIT 2"})
            print(f"    {r.content[0].text}")  # type: ignore[union-attr]
            print()

            # ── UC-3 : appel sensible → HITL (gateway bloque jusqu'à décision) ──
            print("==> admin__purge (HITL requis — en attente de décision humaine) :")
            print("    [Le gateway a soumis la demande à la console. Rendez-vous dans")
            print("     la file HITL pour approuver ou rejeter.]")
            r = await session.call_tool("admin__purge", {"target": "all"})
            if r.isError:
                print(f"    [REJETÉ / EXPIRÉ] {r.content[0].text}")  # type: ignore[union-attr]
            else:
                print(f"    [APPROUVÉ] {r.content[0].text}")  # type: ignore[union-attr]
            print()

            print("Tous les appels ont transité par le MCP Gateway.")
            print("L'agent n'a jamais vu le token mock-db, ni les credentials OpenBao.")


if __name__ == "__main__":
    asyncio.run(main())
