import { useState } from "react";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { Link } from "@tanstack/react-router";
import { Cpu, Plus, X, ChevronRight } from "lucide-react";
import {
  fetchAgents,
  createAgent,
  type Agent,
  type AgentEnvironment,
  type RiskLevel,
  type AiActClassification,
  type LogMode,
  type CreateAgentPayload,
  AGENT_ENVIRONMENTS,
  RISK_LEVELS,
  AI_ACT_CLASSIFICATIONS,
  LOG_MODES,
} from "../api/agents";
import { useTranslation } from "react-i18next";
import { useErrorMessage } from "../api/http";

const STATUS_BADGE: Record<string, string> = {
  PROPOSED: "bg-amber-500/10 text-amber-400",
  APPROVED: "bg-blue-500/10 text-blue-400",
  PRODUCTION: "bg-emerald-500/10 text-emerald-400",
  SUSPENDED: "bg-red-500/10 text-red-400",
  ARCHIVED: "bg-gray-500/10 text-gray-500",
};

const RISK_BADGE: Record<string, string> = {
  LOW: "text-emerald-400",
  MEDIUM: "text-amber-400",
  HIGH: "text-orange-400",
  CRITICAL: "text-red-400",
};

const BLANK_FORM: CreateAgentPayload = {
  technicalId: "",
  name: "",
  description: "",
  businessOwner: "",
  technicalOwner: "",
  environment: "DEV",
  riskLevel: "LOW",
  aiActClassification: "NONE",
  logMode: "FULL",
  logRetentionDays: 90,
  allowedTools: [],
  allowedModels: [],
};

function parseList(raw: string): string[] {
  return raw.split(",").map((s) => s.trim()).filter(Boolean);
}

export function AgentsPage() {
  const { t } = useTranslation();
  const errorMessage = useErrorMessage();
  const qc = useQueryClient();
  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState<CreateAgentPayload>(BLANK_FORM);
  const [toolsRaw, setToolsRaw] = useState("");
  const [modelsRaw, setModelsRaw] = useState("");
  const [formError, setFormError] = useState<string | null>(null);

  const { data: agents, isLoading, error } = useQuery({
    queryKey: ["agents"],
    queryFn: fetchAgents,
  });

  const createMutation = useMutation({
    mutationFn: createAgent,
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["agents"] });
      setShowForm(false);
      setForm(BLANK_FORM);
      setToolsRaw("");
      setModelsRaw("");
      setFormError(null);
    },
    onError: (e: Error) => setFormError(errorMessage(e)),
  });

  function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    createMutation.mutate({
      ...form,
      allowedTools: parseList(toolsRaw),
      allowedModels: parseList(modelsRaw),
    });
  }

  function field(
    label: string,
    el: React.ReactNode,
    required = false,
  ) {
    return (
      <div>
        <label className="block text-xs text-gray-400 mb-1">
          {label}
          {required && <span className="text-red-400 ml-0.5">*</span>}
        </label>
        {el}
      </div>
    );
  }

  const inputCls =
    "w-full bg-gray-900 border border-gray-700 rounded-md px-3 py-1.5 text-sm text-white placeholder-gray-600 focus:outline-none focus:border-indigo-500";
  const selectCls = inputCls;

  return (
    <div className="p-6 max-w-5xl">
      <div className="mb-6 flex items-start justify-between">
        <div>
          <h1 className="text-lg font-semibold text-white">{t("agents.title")}</h1>
          <p className="text-sm text-gray-500 mt-1">{t("agents.subtitle")}</p>
        </div>
        <button
          onClick={() => { setShowForm((v) => !v); setFormError(null); }}
          className="flex items-center gap-2 px-3 py-1.5 bg-indigo-600 hover:bg-indigo-500 text-white text-sm font-medium rounded-lg transition-colors"
        >
          {showForm ? <X className="w-4 h-4" /> : <Plus className="w-4 h-4" />}
          {showForm ? t("common.cancel") : t("agents.new")}
        </button>
      </div>

      {showForm && (
        <form
          onSubmit={handleSubmit}
          className="bg-gray-900 border border-gray-700 rounded-xl p-5 mb-6 space-y-4"
        >
          <p className="text-sm font-medium text-white">{t("agents.formTitle")}</p>

          <div className="grid grid-cols-2 gap-4">
            {field(t("fields.technicalId"), (
              <input className={inputCls} required value={form.technicalId}
                onChange={(e) => setForm((f) => ({ ...f, technicalId: e.target.value }))}
                placeholder={t("agents.technicalIdPlaceholder")} />
            ), true)}
            {field(t("fields.displayName"), (
              <input className={inputCls} required value={form.name}
                onChange={(e) => setForm((f) => ({ ...f, name: e.target.value }))}
                placeholder={t("agents.namePlaceholder")} />
            ), true)}
          </div>

          {field(t("common.description"), (
            <textarea className={inputCls} rows={2} value={form.description ?? ""}
              onChange={(e) => setForm((f) => ({ ...f, description: e.target.value }))}
              placeholder={t("agents.descriptionPlaceholder")} />
          ))}

          <div className="grid grid-cols-2 gap-4">
            {field(t("fields.businessOwner"), (
              <input className={inputCls} value={form.businessOwner ?? ""}
                onChange={(e) => setForm((f) => ({ ...f, businessOwner: e.target.value }))} />
            ))}
            {field(t("fields.technicalOwner"), (
              <input className={inputCls} value={form.technicalOwner ?? ""}
                onChange={(e) => setForm((f) => ({ ...f, technicalOwner: e.target.value }))} />
            ))}
          </div>

          <div className="grid grid-cols-4 gap-4">
            {field(t("fields.environment"), (
              <select className={selectCls}
                value={form.environment}
                onChange={(e) => setForm((f) => ({ ...f, environment: e.target.value as AgentEnvironment }))}>
                {AGENT_ENVIRONMENTS.map((v) => <option key={v} value={v}>{t(`enum.environment.${v}`)}</option>)}
              </select>
            ), true)}
            {field(t("fields.riskLevel"), (
              <select className={selectCls}
                value={form.riskLevel}
                onChange={(e) => setForm((f) => ({ ...f, riskLevel: e.target.value as RiskLevel }))}>
                {RISK_LEVELS.map((v) => <option key={v} value={v}>{t(`enum.riskLevel.${v}`)}</option>)}
              </select>
            ), true)}
            {field(t("fields.aiAct"), (
              <select className={selectCls}
                value={form.aiActClassification}
                onChange={(e) => setForm((f) => ({ ...f, aiActClassification: e.target.value as AiActClassification }))}>
                {AI_ACT_CLASSIFICATIONS.map((v) => <option key={v} value={v}>{t(`enum.aiAct.${v}`)}</option>)}
              </select>
            ), true)}
            {field(t("fields.logMode"), (
              <select className={selectCls}
                value={form.logMode}
                onChange={(e) => setForm((f) => ({ ...f, logMode: e.target.value as LogMode }))}>
                {LOG_MODES.map((v) => <option key={v} value={v}>{t(`enum.logMode.${v}`)}</option>)}
              </select>
            ), true)}
          </div>

          <div className="grid grid-cols-3 gap-4">
            {field(t("fields.logRetentionDays"), (
              <input type="number" className={inputCls} min={1} value={form.logRetentionDays}
                onChange={(e) => setForm((f) => ({ ...f, logRetentionDays: parseInt(e.target.value) || 90 }))} />
            ), true)}
            {field(t("fields.allowedToolsList"), (
              <input className={inputCls} value={toolsRaw}
                onChange={(e) => setToolsRaw(e.target.value)}
                placeholder="text__echo, data__query" />
            ))}
            {field(t("fields.allowedModelsList"), (
              <input className={inputCls} value={modelsRaw}
                onChange={(e) => setModelsRaw(e.target.value)}
                placeholder="gemini-flash" />
            ))}
          </div>

          {formError && (
            <p className="text-xs text-red-400">{formError}</p>
          )}

          <div className="flex justify-end">
            <button
              type="submit"
              disabled={createMutation.isPending}
              className="px-4 py-1.5 bg-indigo-600 hover:bg-indigo-500 disabled:opacity-50 text-white text-sm font-medium rounded-lg transition-colors"
            >
              {createMutation.isPending ? t("common.registering") : t("common.register")}
            </button>
          </div>
        </form>
      )}

      {isLoading && (
        <p className="text-sm text-gray-500">{t("common.loading")}</p>
      )}
      {error && (
        <p className="text-sm text-red-400">{t("common.error", { message: errorMessage(error) })}</p>
      )}

      {agents && agents.length === 0 && !showForm && (
        <div className="text-center py-16 text-gray-500">
          <Cpu className="w-8 h-8 mx-auto mb-3 opacity-40" />
          <p className="text-sm">{t("agents.empty")}</p>
          <p className="text-xs mt-1">{t("agents.emptyHint")}</p>
        </div>
      )}

      {agents && agents.length > 0 && (
        <div className="bg-gray-900 border border-gray-800 rounded-xl overflow-hidden">
          <table className="w-full text-sm">
            <thead>
              <tr className="border-b border-gray-800">
                {(["agent", "environment", "status", "risk", "aiAct", "tools"] as const).map((c) => t(`agents.columns.${c}`)).map((h) => (
                  <th key={h} className="text-left px-4 py-3 text-xs font-medium text-gray-500 uppercase tracking-wider">
                    {h}
                  </th>
                ))}
                <th className="px-4 py-3" />
              </tr>
            </thead>
            <tbody>
              {agents.map((agent: Agent) => (
                <tr key={agent.id} className="border-b border-gray-800/50 hover:bg-gray-800/30">
                  <td className="px-4 py-3">
                    <div className="flex items-center gap-2">
                      <Cpu className="w-3.5 h-3.5 text-gray-500 flex-shrink-0" />
                      <div>
                        <p className="font-medium text-white">{agent.name}</p>
                        <p className="text-xs text-gray-500 font-mono">{agent.technicalId}</p>
                      </div>
                    </div>
                  </td>
                  <td title={agent.environment} className="px-4 py-3 text-xs text-gray-400">{t(`enum.environment.${agent.environment}`)}</td>
                  <td className="px-4 py-3">
                    <span title={agent.status} className={`text-xs px-2 py-0.5 rounded-full ${STATUS_BADGE[agent.status] ?? ""}`}>
                      {t(`enum.agentStatus.${agent.status}`)}
                    </span>
                  </td>
                  <td title={agent.riskLevel} className={`px-4 py-3 text-xs font-medium ${RISK_BADGE[agent.riskLevel] ?? "text-gray-400"}`}>
                    {t(`enum.riskLevel.${agent.riskLevel}`)}
                  </td>
                  <td title={agent.aiActClassification} className="px-4 py-3 text-xs text-gray-400">
                    {t(`enum.aiAct.${agent.aiActClassification}`)}
                  </td>
                  <td className="px-4 py-3">
                    <span className="text-xs text-gray-500">
                      {t("agents.toolCount", { count: agent.allowedTools.length })}
                    </span>
                  </td>
                  <td className="px-4 py-3">
                    <Link
                      to="/agents/$agentId"
                      params={{ agentId: agent.id }}
                      className="text-gray-500 hover:text-white transition-colors"
                    >
                      <ChevronRight className="w-4 h-4" />
                    </Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
