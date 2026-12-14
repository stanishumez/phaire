import { ensureOk } from "./http";
import { getAccessToken } from "../lib/auth";

export async function downloadAuditCsv(
  type: "hitl" | "agents",
  from: string,
  to: string,
): Promise<void> {
  const token = getAccessToken();
  const res = await fetch(`/api/audit/export/${type}?from=${from}&to=${to}`, {
    headers: token ? { Authorization: `Bearer ${token}` } : {},
  });
  await ensureOk(res);
  const blob = await res.blob();
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = `audit-${type}-${from}-${to}.csv`;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);
}
