import { useState } from "react";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { Shield, Download, Trash2, Users, Bot, CheckCircle, AlertTriangle } from "lucide-react";
import {
  listDpoAgents, exportDpoAgent, purgeDpoAgent,
  listDpoUsers, exportDpoUser, purgeDpoUser,
  type AgentPrivacyEntry, type UserPrivacyEntry,
} from "../api/dpo";
import type { LogMode } from "../api/agents";
import { useTranslation } from "react-i18next";
import { formatDate } from "../lib/format";

/** Nom d'affichage posé par l'anonymisation RGPD (ADR-014) ; l'ancien libellé français est aussi reconnu. */
const DELETED_MARKERS = new Set(["[deleted]", "[supprimé RGPD]"]);

// ── Log mode badge ────────────────────────────────────────────────────────────

const LOG_MODE_COLOR: Record<string, string> = {
  FULL: "bg-red-500/15 text-red-300",
  PSEUDONYMISED: "bg-yellow-500/15 text-yellow-300",
  METADATA_ONLY: "bg-green-500/15 text-green-300",
};

function LogModeBadge({ mode }: { mode: LogMode }) {
  const { t } = useTranslation();
  return (
    <span title={mode} className={`px-2 py-0.5 rounded text-xs font-medium ${LOG_MODE_COLOR[mode] ?? "bg-gray-700 text-gray-300"}`}>
      {t(`enum.logMode.${mode}`)}
    </span>
  );
}

// ── Confirmation overlay ──────────────────────────────────────────────────────

function ConfirmPurge({ label, onConfirm, onCancel }: { label: string; onConfirm: () => void; onCancel: () => void }) {
  const { t } = useTranslation();
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60">
      <div className="bg-gray-900 border border-red-800 rounded-xl p-6 max-w-sm w-full mx-4">
        <div className="flex items-start gap-3 mb-4">
          <AlertTriangle className="w-5 h-5 text-red-400 flex-shrink-0 mt-0.5" />
          <div>
            <p className="font-semibold text-white">{t("dpo.confirmTitle")}</p>
            <p className="text-sm text-gray-400 mt-1">{label}</p>
          </div>
        </div>
        <div className="flex gap-3 justify-end">
          <button onClick={onCancel} className="px-4 py-2 text-sm bg-gray-700 hover:bg-gray-600 text-gray-200 rounded-lg">
            {t("common.cancel")}
          </button>
          <button onClick={onConfirm} className="px-4 py-2 text-sm bg-red-600 hover:bg-red-500 text-white font-semibold rounded-lg">
            {t("dpo.purge")}
          </button>
        </div>
      </div>
    </div>
  );
}

// ── Agents tab ────────────────────────────────────────────────────────────────

function AgentsTab() {
  const { t } = useTranslation();
  const qc = useQueryClient();
  const { data: agents = [], isLoading } = useQuery({ queryKey: ["dpo-agents"], queryFn: listDpoAgents });
  const [purgeTarget, setPurgeTarget] = useState<AgentPrivacyEntry | null>(null);
  const [purgeResult, setPurgeResult] = useState<{ id: string; count: number } | null>(null);
  const [exportingId, setExportingId] = useState<string | null>(null);

  const purgeMutation = useMutation({
    mutationFn: (id: string) => purgeDpoAgent(id),
    onSuccess: (result, id) => {
      setPurgeResult({ id, count: result.deletedHitlRequests });
      setPurgeTarget(null);
      qc.invalidateQueries({ queryKey: ["dpo-agents"] });
    },
  });

  async function handleExport(agent: AgentPrivacyEntry) {
    setExportingId(agent.id);
    try { await exportDpoAgent(agent.id); } finally { setExportingId(null); }
  }

  if (isLoading) return <p className="text-gray-400 text-sm p-4">{t("common.loading")}</p>;

  return (
    <>
      {purgeTarget && (
        <ConfirmPurge
          label={t("dpo.agentPurgeConfirm", { name: purgeTarget.name, count: purgeTarget.hitlCount })}
          onConfirm={() => purgeMutation.mutate(purgeTarget.id)}
          onCancel={() => setPurgeTarget(null)}
        />
      )}

      {purgeResult && (
        <div className="flex items-center gap-2 text-sm text-green-400 bg-green-950/40 border border-green-800 rounded-lg px-3 py-2 mb-4">
          <CheckCircle className="w-4 h-4" />
          {t("dpo.agentPurged", { count: purgeResult.count })}
          <button onClick={() => setPurgeResult(null)} className="ml-auto text-green-600 hover:text-green-400">✕</button>
        </div>
      )}

      <div className="overflow-auto rounded-xl border border-gray-800">
        <table className="w-full text-sm">
          <thead className="bg-gray-900/60 text-gray-400 text-xs uppercase">
            <tr>
              <th className="px-4 py-3 text-left">{t("dpo.columns.agent")}</th>
              <th className="px-4 py-3 text-left">{t("dpo.columns.logMode")}</th>
              <th className="px-4 py-3 text-left">{t("dpo.columns.retention")}</th>
              <th className="px-4 py-3 text-left">{t("dpo.columns.owner")}</th>
              <th className="px-4 py-3 text-right">{t("dpo.columns.hitl")}</th>
              <th className="px-4 py-3 text-right">{t("dpo.columns.actions")}</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-800">
            {agents.map((a) => (
              <tr key={a.id} className="hover:bg-gray-800/40">
                <td className="px-4 py-3">
                  <p className="font-medium text-white">{a.name}</p>
                  <p className="text-xs text-gray-500">{a.technicalId}</p>
                </td>
                <td className="px-4 py-3"><LogModeBadge mode={a.logMode} /></td>
                <td className="px-4 py-3 text-gray-300">{t("dpo.retentionDays", { count: a.logRetentionDays })}</td>
                <td className="px-4 py-3 text-gray-400 text-xs">
                  {a.businessOwner ?? "—"}
                </td>
                <td className="px-4 py-3 text-right text-gray-300">{a.hitlCount}</td>
                <td className="px-4 py-3">
                  <div className="flex items-center gap-2 justify-end">
                    <button
                      onClick={() => handleExport(a)}
                      disabled={exportingId === a.id}
                      title={t("dpo.exportCsv")}
                      className="p-1.5 text-gray-400 hover:text-indigo-300 hover:bg-indigo-500/10 rounded disabled:opacity-40"
                    >
                      <Download className="w-4 h-4" />
                    </button>
                    <button
                      onClick={() => setPurgeTarget(a)}
                      disabled={a.hitlCount === 0}
                      title={t("dpo.purgeHitl")}
                      className="p-1.5 text-gray-400 hover:text-red-300 hover:bg-red-500/10 rounded disabled:opacity-30"
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                </td>
              </tr>
            ))}
            {agents.length === 0 && (
              <tr><td colSpan={6} className="px-4 py-8 text-center text-gray-500">{t("dpo.noAgents")}</td></tr>
            )}
          </tbody>
        </table>
      </div>
    </>
  );
}

// ── Users tab ─────────────────────────────────────────────────────────────────

function UsersTab() {
  const { t } = useTranslation();
  const qc = useQueryClient();
  const { data: users = [], isLoading } = useQuery({ queryKey: ["dpo-users"], queryFn: listDpoUsers });
  const [purgeTarget, setPurgeTarget] = useState<UserPrivacyEntry | null>(null);
  const [purgeResult, setPurgeResult] = useState<{ username: string; passkeys: number } | null>(null);
  const [exportingId, setExportingId] = useState<string | null>(null);

  const purgeMutation = useMutation({
    mutationFn: (u: UserPrivacyEntry) => purgeDpoUser(u.id),
    onSuccess: (result, u) => {
      setPurgeResult({ username: u.username, passkeys: result.deletedPasskeys });
      setPurgeTarget(null);
      qc.invalidateQueries({ queryKey: ["dpo-users"] });
    },
  });

  async function handleExport(user: UserPrivacyEntry) {
    setExportingId(user.id);
    try { await exportDpoUser(user.id); } finally { setExportingId(null); }
  }

  if (isLoading) return <p className="text-gray-400 text-sm p-4">{t("common.loading")}</p>;

  return (
    <>
      {purgeTarget && (
        <ConfirmPurge
          label={t("dpo.userPurgeConfirm", { name: purgeTarget.username, count: purgeTarget.passkeyCount })}
          onConfirm={() => purgeMutation.mutate(purgeTarget)}
          onCancel={() => setPurgeTarget(null)}
        />
      )}

      {purgeResult && (
        <div className="flex items-center gap-2 text-sm text-green-400 bg-green-950/40 border border-green-800 rounded-lg px-3 py-2 mb-4">
          <CheckCircle className="w-4 h-4" />
          {t("dpo.userPurged", { name: purgeResult.username, count: purgeResult.passkeys })}
          <button onClick={() => setPurgeResult(null)} className="ml-auto text-green-600 hover:text-green-400">✕</button>
        </div>
      )}

      <div className="overflow-auto rounded-xl border border-gray-800">
        <table className="w-full text-sm">
          <thead className="bg-gray-900/60 text-gray-400 text-xs uppercase">
            <tr>
              <th className="px-4 py-3 text-left">{t("dpo.columns.user")}</th>
              <th className="px-4 py-3 text-left">{t("dpo.columns.created")}</th>
              <th className="px-4 py-3 text-right">{t("dpo.columns.passkeys")}</th>
              <th className="px-4 py-3 text-right">{t("dpo.columns.actions")}</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-800">
            {users.map((u) => (
              <tr key={u.id} className="hover:bg-gray-800/40">
                <td className="px-4 py-3">
                  <p className="font-medium text-white">{u.username}</p>
                  <p className="text-xs text-gray-500">
                    {DELETED_MARKERS.has(u.displayName) ? t("dpo.deletedUser") : u.displayName}
                  </p>
                </td>
                <td className="px-4 py-3 text-gray-400 text-xs">
                  {formatDate(u.createdAt)}
                </td>
                <td className="px-4 py-3 text-right text-gray-300">{u.passkeyCount}</td>
                <td className="px-4 py-3">
                  <div className="flex items-center gap-2 justify-end">
                    <button
                      onClick={() => handleExport(u)}
                      disabled={exportingId === u.id}
                      title={t("dpo.exportJson")}
                      className="p-1.5 text-gray-400 hover:text-indigo-300 hover:bg-indigo-500/10 rounded disabled:opacity-40"
                    >
                      <Download className="w-4 h-4" />
                    </button>
                    <button
                      onClick={() => setPurgeTarget(u)}
                      title={t("dpo.purgePersonal")}
                      className="p-1.5 text-gray-400 hover:text-red-300 hover:bg-red-500/10 rounded"
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                </td>
              </tr>
            ))}
            {users.length === 0 && (
              <tr><td colSpan={4} className="px-4 py-8 text-center text-gray-500">{t("dpo.noUsers")}</td></tr>
            )}
          </tbody>
        </table>
      </div>
    </>
  );
}

// ── Page ──────────────────────────────────────────────────────────────────────

type Tab = "agents" | "users";

export function DpoPage() {
  const { t } = useTranslation();
  const [tab, setTab] = useState<Tab>("agents");

  return (
    <div className="p-8 max-w-5xl mx-auto">
      <div className="flex items-center gap-3 mb-8">
        <Shield className="w-7 h-7 text-indigo-400" />
        <div>
          <h1 className="text-2xl font-bold text-white">{t("dpo.title")}</h1>
          <p className="text-sm text-gray-400">{t("dpo.subtitle")}</p>
        </div>
      </div>

      <div className="flex gap-1 mb-6 bg-gray-900/60 p-1 rounded-lg w-fit">
        <button
          onClick={() => setTab("agents")}
          className={`flex items-center gap-2 px-4 py-2 text-sm rounded-md transition-colors ${
            tab === "agents" ? "bg-indigo-500/20 text-indigo-300" : "text-gray-400 hover:text-white"
          }`}
        >
          <Bot className="w-4 h-4" /> {t("dpo.tabs.agents")}
        </button>
        <button
          onClick={() => setTab("users")}
          className={`flex items-center gap-2 px-4 py-2 text-sm rounded-md transition-colors ${
            tab === "users" ? "bg-indigo-500/20 text-indigo-300" : "text-gray-400 hover:text-white"
          }`}
        >
          <Users className="w-4 h-4" /> {t("dpo.tabs.users")}
        </button>
      </div>

      {tab === "agents" ? <AgentsTab /> : <UsersTab />}
    </div>
  );
}
