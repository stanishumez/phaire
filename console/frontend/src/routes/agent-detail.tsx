import { useState } from "react";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { useParams, Link } from "@tanstack/react-router";
import { ChevronLeft, Pencil, PauseCircle, CheckCircle, Rocket, X, Check } from "lucide-react";
import {
  fetchAgent,
  updateAgent,
  approveAgent,
  promoteAgent,
  suspendAgent,
  type Agent,
  type AgentEnvironment,
  type RiskLevel,
  type AiActClassification,
  type LogMode,
  type UpdateAgentPayload,
  AGENT_ENVIRONMENTS,
  RISK_LEVELS,
  AI_ACT_CLASSIFICATIONS,
  LOG_MODES,
} from "../api/agents";
import { useTranslation } from "react-i18next";
import { useErrorMessage } from "../api/http";
import { formatDateTime } from "../lib/format";

const STATUS_BADGE: Record<string, string> = {
  PROPOSED: "bg-amber-500/10 text-amber-400",
  APPROVED: "bg-blue-500/10 text-blue-400",
  PRODUCTION: "bg-emerald-500/10 text-emerald-400",
  SUSPENDED: "bg-red-500/10 text-red-400",
  ARCHIVED: "bg-gray-500/10 text-gray-500",
};

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <div className="bg-gray-900 border border-gray-800 rounded-xl p-5">
      <p className="text-xs font-medium text-gray-500 uppercase tracking-wider mb-4">{title}</p>
      {children}
    </div>
  );
}

function Row({ label, value }: { label: string; value: React.ReactNode }) {
  return (
    <div className="flex items-start justify-between py-1.5 border-b border-gray-800/60 last:border-0">
      <span className="text-xs text-gray-500 w-40 flex-shrink-0">{label}</span>
      <span className="text-sm text-white text-right">{value ?? <span className="text-gray-500">—</span>}</span>
    </div>
  );
}

const inputCls =
  "w-full bg-gray-800 border border-gray-700 rounded-md px-3 py-1.5 text-sm text-white placeholder-gray-600 focus:outline-none focus:border-indigo-500";
const selectCls = inputCls;

function agentToPayload(a: Agent): UpdateAgentPayload & { toolsRaw: string; modelsRaw: string } {
  return {
    name: a.name,
    description: a.description ?? "",
    businessOwner: a.businessOwner ?? "",
    technicalOwner: a.technicalOwner ?? "",
    environment: a.environment,
    riskLevel: a.riskLevel,
    aiActClassification: a.aiActClassification,
    logMode: a.logMode,
    logRetentionDays: a.logRetentionDays,
    allowedTools: a.allowedTools,
    allowedModels: a.allowedModels,
    toolsRaw: a.allowedTools.join(", "),
    modelsRaw: a.allowedModels.join(", "),
  };
}

function parseList(raw: string): string[] {
  return raw.split(",").map((s) => s.trim()).filter(Boolean);
}

export function AgentDetailPage() {
  const { t } = useTranslation();
  const errorMessage = useErrorMessage();
  const { agentId } = useParams({ from: "/auth/agents/$agentId" });
  const qc = useQueryClient();
  const [editing, setEditing] = useState(false);
  const [form, setForm] = useState<UpdateAgentPayload & { toolsRaw: string; modelsRaw: string } | null>(null);
  const [editError, setEditError] = useState<string | null>(null);

  const { data: agent, isLoading, error } = useQuery({
    queryKey: ["agents", agentId],
    queryFn: () => fetchAgent(agentId),
  });

  const updateMutation = useMutation({
    mutationFn: (payload: UpdateAgentPayload) => updateAgent(agentId, payload),
    onSuccess: (updated) => {
      qc.setQueryData(["agents", agentId], updated);
      qc.invalidateQueries({ queryKey: ["agents"] });
      setEditing(false);
      setEditError(null);
    },
    onError: (e: Error) => setEditError(errorMessage(e)),
  });

  const approveMutation = useMutation({
    mutationFn: () => approveAgent(agentId),
    onSuccess: (updated) => { qc.setQueryData(["agents", agentId], updated); qc.invalidateQueries({ queryKey: ["agents"] }); },
  });

  const promoteMutation = useMutation({
    mutationFn: () => promoteAgent(agentId),
    onSuccess: (updated) => { qc.setQueryData(["agents", agentId], updated); qc.invalidateQueries({ queryKey: ["agents"] }); },
  });

  const suspendMutation = useMutation({
    mutationFn: () => suspendAgent(agentId),
    onSuccess: (updated) => { qc.setQueryData(["agents", agentId], updated); qc.invalidateQueries({ queryKey: ["agents"] }); },
  });

  function startEdit() {
    if (agent) {
      setForm(agentToPayload(agent));
      setEditing(true);
      setEditError(null);
    }
  }

  function handleUpdate(e: React.FormEvent) {
    e.preventDefault();
    if (!form) return;
    updateMutation.mutate({
      ...form,
      allowedTools: parseList(form.toolsRaw),
      allowedModels: parseList(form.modelsRaw),
    });
  }

  if (isLoading) return <div className="p-6 text-sm text-gray-500">{t("common.loading")}</div>;
  if (error || !agent) return <div className="p-6 text-sm text-red-400">{t("agentDetail.notFound")}</div>;

  const canApprove = agent.status === "PROPOSED";
  const canPromote = agent.status === "APPROVED";
  const canSuspend = agent.status !== "SUSPENDED" && agent.status !== "ARCHIVED";

  return (
    <div className="p-6 max-w-3xl">
      <div className="mb-6">
        <Link to="/agents" className="flex items-center gap-1 text-xs text-gray-500 hover:text-gray-300 mb-4 transition-colors">
          <ChevronLeft className="w-3.5 h-3.5" /> {t("agents.title")}
        </Link>
        <div className="flex items-start justify-between">
          <div>
            <div className="flex items-center gap-3">
              <h1 className="text-lg font-semibold text-white">{agent.name}</h1>
              <span title={agent.status} className={`text-xs px-2 py-0.5 rounded-full ${STATUS_BADGE[agent.status] ?? ""}`}>
                {t(`enum.agentStatus.${agent.status}`)}
              </span>
            </div>
            <p className="text-xs text-gray-500 font-mono mt-1">{agent.technicalId}</p>
          </div>
          {!editing && (
            <div className="flex gap-2">
              <button
                onClick={startEdit}
                className="flex items-center gap-1.5 px-3 py-1.5 text-sm text-gray-400 hover:text-white border border-gray-700 hover:border-gray-500 rounded-lg transition-colors"
              >
                <Pencil className="w-3.5 h-3.5" /> {t("common.edit")}
              </button>
              {canApprove && (
                <button
                  onClick={() => approveMutation.mutate()}
                  disabled={approveMutation.isPending}
                  className="flex items-center gap-1.5 px-3 py-1.5 text-sm text-blue-400 border border-blue-900/50 hover:border-blue-700 rounded-lg transition-colors disabled:opacity-50"
                >
                  <CheckCircle className="w-3.5 h-3.5" /> {t("agentDetail.approve")}
                </button>
              )}
              {canPromote && (
                <button
                  onClick={() => promoteMutation.mutate()}
                  disabled={promoteMutation.isPending}
                  className="flex items-center gap-1.5 px-3 py-1.5 text-sm text-emerald-400 border border-emerald-900/50 hover:border-emerald-700 rounded-lg transition-colors disabled:opacity-50"
                >
                  <Rocket className="w-3.5 h-3.5" /> {t("agentDetail.promote")}
                </button>
              )}
              {canSuspend && (
                <button
                  onClick={() => suspendMutation.mutate()}
                  disabled={suspendMutation.isPending}
                  className="flex items-center gap-1.5 px-3 py-1.5 text-sm text-red-400 border border-red-900/50 hover:border-red-700 rounded-lg transition-colors disabled:opacity-50"
                >
                  <PauseCircle className="w-3.5 h-3.5" /> {t("agentDetail.suspend")}
                </button>
              )}
            </div>
          )}
        </div>
      </div>

      {!editing ? (
        <div className="space-y-4">
          <Section title={t("agentDetail.identity")}>
            <Row label={t("common.description")} value={agent.description} />
            <Row label={t("fields.businessOwner")} value={agent.businessOwner} />
            <Row label={t("fields.technicalOwner")} value={agent.technicalOwner} />
            <Row label={t("fields.environment")} value={<span title={agent.environment}>{t(`enum.environment.${agent.environment}`)}</span>} />
          </Section>

          <Section title={t("agentDetail.governance")}>
            <Row label={t("fields.riskLevel")} value={<span title={agent.riskLevel}>{t(`enum.riskLevel.${agent.riskLevel}`)}</span>} />
            <Row label={t("fields.aiAct")} value={<span title={agent.aiActClassification}>{t(`enum.aiAct.${agent.aiActClassification}`)}</span>} />
            <Row label={t("fields.logMode")} value={<span title={agent.logMode}>{t(`enum.logMode.${agent.logMode}`)}</span>} />
            <Row label={t("fields.logRetention")} value={t("agentDetail.retentionDays", { count: agent.logRetentionDays })} />
          </Section>

          <Section title={t("agentDetail.allowedTools")}>
            {agent.allowedTools.length === 0 ? (
              <p className="text-xs text-gray-500">{t("agentDetail.noTools")}</p>
            ) : (
              <div className="flex flex-wrap gap-1.5">
                {agent.allowedTools.map((t) => (
                  <span key={t} className="text-xs bg-gray-800 text-gray-400 px-2 py-0.5 rounded font-mono">
                    {t}
                  </span>
                ))}
              </div>
            )}
          </Section>

          <Section title={t("agentDetail.allowedModels")}>
            {agent.allowedModels.length === 0 ? (
              <p className="text-xs text-gray-500">{t("agentDetail.noModels")}</p>
            ) : (
              <div className="flex flex-wrap gap-1.5">
                {agent.allowedModels.map((m) => (
                  <span key={m} className="text-xs bg-gray-800 text-gray-400 px-2 py-0.5 rounded font-mono">
                    {m}
                  </span>
                ))}
              </div>
            )}
          </Section>

          <div className="text-xs text-gray-500 pt-2">
            {t("agentDetail.timestamps", { created: formatDateTime(agent.createdAt), updated: formatDateTime(agent.updatedAt) })}
          </div>
        </div>
      ) : (
        form && (
          <form onSubmit={handleUpdate} className="space-y-4">
            <div className="flex items-center justify-between mb-2">
              <p className="text-sm font-medium text-white">{t("agentDetail.editTitle")}</p>
              <button type="button" onClick={() => setEditing(false)} className="text-gray-500 hover:text-gray-300">
                <X className="w-4 h-4" />
              </button>
            </div>

            <Section title={t("agentDetail.identity")}>
              <div className="space-y-3">
                <div>
                  <label className="block text-xs text-gray-400 mb-1">{t("fields.displayName")} <span className="text-red-400">*</span></label>
                  <input className={inputCls} required value={form.name}
                    onChange={(e) => setForm((f) => f && ({ ...f, name: e.target.value }))} />
                </div>
                <div>
                  <label className="block text-xs text-gray-400 mb-1">{t("common.description")}</label>
                  <textarea className={inputCls} rows={2} value={form.description ?? ""}
                    onChange={(e) => setForm((f) => f && ({ ...f, description: e.target.value }))} />
                </div>
                <div className="grid grid-cols-2 gap-3">
                  <div>
                    <label className="block text-xs text-gray-400 mb-1">{t("fields.businessOwner")}</label>
                    <input className={inputCls} value={form.businessOwner ?? ""}
                      onChange={(e) => setForm((f) => f && ({ ...f, businessOwner: e.target.value }))} />
                  </div>
                  <div>
                    <label className="block text-xs text-gray-400 mb-1">{t("fields.technicalOwner")}</label>
                    <input className={inputCls} value={form.technicalOwner ?? ""}
                      onChange={(e) => setForm((f) => f && ({ ...f, technicalOwner: e.target.value }))} />
                  </div>
                </div>
                <div>
                  <label className="block text-xs text-gray-400 mb-1">{t("fields.environment")}</label>
                  <select className={selectCls} value={form.environment}
                    onChange={(e) => setForm((f) => f && ({ ...f, environment: e.target.value as AgentEnvironment }))}>
                    {AGENT_ENVIRONMENTS.map((v) => <option key={v} value={v}>{t(`enum.environment.${v}`)}</option>)}
                  </select>
                </div>
              </div>
            </Section>

            <Section title={t("agentDetail.governance")}>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs text-gray-400 mb-1">{t("fields.riskLevel")}</label>
                  <select className={selectCls} value={form.riskLevel}
                    onChange={(e) => setForm((f) => f && ({ ...f, riskLevel: e.target.value as RiskLevel }))}>
                    {RISK_LEVELS.map((v) => <option key={v} value={v}>{t(`enum.riskLevel.${v}`)}</option>)}
                  </select>
                </div>
                <div>
                  <label className="block text-xs text-gray-400 mb-1">{t("fields.aiAct")}</label>
                  <select className={selectCls} value={form.aiActClassification}
                    onChange={(e) => setForm((f) => f && ({ ...f, aiActClassification: e.target.value as AiActClassification }))}>
                    {AI_ACT_CLASSIFICATIONS.map((v) => <option key={v} value={v}>{t(`enum.aiAct.${v}`)}</option>)}
                  </select>
                </div>
                <div>
                  <label className="block text-xs text-gray-400 mb-1">{t("fields.logMode")}</label>
                  <select className={selectCls} value={form.logMode}
                    onChange={(e) => setForm((f) => f && ({ ...f, logMode: e.target.value as LogMode }))}>
                    {LOG_MODES.map((v) => <option key={v} value={v}>{t(`enum.logMode.${v}`)}</option>)}
                  </select>
                </div>
                <div>
                  <label className="block text-xs text-gray-400 mb-1">{t("fields.logRetentionDays")}</label>
                  <input type="number" className={inputCls} min={1} value={form.logRetentionDays}
                    onChange={(e) => setForm((f) => f && ({ ...f, logRetentionDays: parseInt(e.target.value) || 90 }))} />
                </div>
              </div>
            </Section>

            <Section title={t("agentDetail.toolsAndModels")}>
              <div className="space-y-3">
                <div>
                  <label className="block text-xs text-gray-400 mb-1">{t("fields.allowedToolsList")}</label>
                  <input className={inputCls} value={form.toolsRaw}
                    onChange={(e) => setForm((f) => f && ({ ...f, toolsRaw: e.target.value }))}
                    placeholder="text__echo, data__query" />
                </div>
                <div>
                  <label className="block text-xs text-gray-400 mb-1">{t("fields.allowedModelsList")}</label>
                  <input className={inputCls} value={form.modelsRaw}
                    onChange={(e) => setForm((f) => f && ({ ...f, modelsRaw: e.target.value }))}
                    placeholder="gemini-flash" />
                </div>
              </div>
            </Section>

            {editError && <p className="text-xs text-red-400">{editError}</p>}

            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setEditing(false)}
                className="px-4 py-1.5 text-sm text-gray-400 hover:text-white border border-gray-700 rounded-lg transition-colors">
                {t("common.cancel")}
              </button>
              <button type="submit" disabled={updateMutation.isPending}
                className="flex items-center gap-1.5 px-4 py-1.5 bg-indigo-600 hover:bg-indigo-500 disabled:opacity-50 text-white text-sm font-medium rounded-lg transition-colors">
                <Check className="w-3.5 h-3.5" />
                {updateMutation.isPending ? t("common.saving") : t("common.save")}
              </button>
            </div>
          </form>
        )
      )}
    </div>
  );
}
