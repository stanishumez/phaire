import { ensureOk } from "./http";
import { getAccessToken } from "../lib/auth";

function authHeaders(): Record<string, string> {
  const token = getAccessToken();
  return token ? { Authorization: `Bearer ${token}` } : {};
}

export interface KillSwitchResult {
  suspendedAgents: number;
  disabledTools: number;
}

export async function activateKillSwitch(): Promise<KillSwitchResult> {
  const res = await fetch("/api/admin/kill-switch", {
    method: "POST",
    headers: authHeaders(),
  });
  await ensureOk(res);
  return res.json();
}
