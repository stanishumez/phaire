import { useState } from "react";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { Link } from "@tanstack/react-router";
import { Wrench, Plus, X, ChevronRight } from "lucide-react";
import {
  fetchTools,
  createTool,
  cleanRouting,
  TOOL_CATEGORIES,
  type Tool,
  type ToolCategory,
  type CreateToolPayload,
} from "../api/tools";
import { RISK_LEVELS, type RiskLevel } from "../api/agents";
import { useTranslation } from "react-i18next";
import { useErrorMessage } from "../api/http";
import { GatewayRoutingFields } from "../components/GatewayRoutingFields";

const CATEGORY_BADGE: Record<ToolCategory, string> = {
  READ: "bg-blue-500/10 text-blue-400",
  WRITE: "bg-amber-500/10 text-amber-400",
  DELETE: "bg-red-500/10 text-red-400",
  EXTERNAL_CALL: "bg-purple-500/10 text-purple-400",
  ADMIN: "bg-orange-500/10 text-orange-400",
  DATA_EXPORT: "bg-cyan-500/10 text-cyan-400",
};

const RISK_COLOR: Record<string, string> = {
  LOW: "text-emerald-400",
  MEDIUM: "text-amber-400",
  HIGH: "text-orange-400",
  CRITICAL: "text-red-400",
};

const BLANK: CreateToolPayload = {
  name: "",
  mcpServer: "",
  description: "",
  category: "READ",
  riskLevel: "LOW",
  requiresSecret: false,
  hitlByDefault: false,
  inputSchema: "",
  outputSchema: "",
  upstreamUrl: "",
  secretVaultPath: "",
  secretVaultKey: "",
  secretParamName: "",
};

export function ToolsPage() {
  const { t } = useTranslation();
  const errorMessage = useErrorMessage();
  const qc = useQueryClient();
  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState<CreateToolPayload>(BLANK);
  const [formError, setFormError] = useState<string | null>(null);

  const { data: tools, isLoading, error } = useQuery({
    queryKey: ["tools"],
    queryFn: fetchTools,
  });

  const createMutation = useMutation({
    mutationFn: createTool,
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["tools"] });
      setShowForm(false);
      setForm(BLANK);
      setFormError(null);
    },
    onError: (e: Error) => setFormError(errorMessage(e)),
  });

  function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    createMutation.mutate({
      ...form,
      inputSchema: form.inputSchema || undefined,
      outputSchema: form.outputSchema || undefined,
      ...cleanRouting(form),
    });
  }

  const inputCls =
    "w-full bg-gray-900 border border-gray-700 rounded-md px-3 py-1.5 text-sm text-white placeholder-gray-600 focus:outline-none focus:border-indigo-500";

  return (
    <div className="p-6 max-w-5xl">
      <div className="mb-6 flex items-start justify-between">
        <div>
          <h1 className="text-lg font-semibold text-white">{t("tools.title")}</h1>
          <p className="text-sm text-gray-500 mt-1">{t("tools.subtitle")}</p>
        </div>
        <button
          onClick={() => { setShowForm((v) => !v); setFormError(null); }}
          className="flex items-center gap-2 px-3 py-1.5 bg-indigo-600 hover:bg-indigo-500 text-white text-sm font-medium rounded-lg transition-colors"
        >
          {showForm ? <X className="w-4 h-4" /> : <Plus className="w-4 h-4" />}
          {showForm ? t("common.cancel") : t("tools.new")}
        </button>
      </div>

      {showForm && (
        <form onSubmit={handleSubmit} className="bg-gray-900 border border-gray-700 rounded-xl p-5 mb-6 space-y-4">
          <p className="text-sm font-medium text-white">{t("tools.formTitle")}</p>

          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-xs text-gray-400 mb-1">{t("fields.technicalName")} <span className="text-red-400">*</span></label>
              <input className={inputCls} required value={form.name}
                onChange={(e) => setForm((f) => ({ ...f, name: e.target.value }))}
                placeholder={t("tools.namePlaceholder")} />
            </div>
            <div>
              <label className="block text-xs text-gray-400 mb-1">{t("fields.sourceServer")} <span className="text-red-400">*</span></label>
              <input className={inputCls} required value={form.mcpServer}
                onChange={(e) => setForm((f) => ({ ...f, mcpServer: e.target.value }))}
                placeholder={t("tools.serverPlaceholder")} />
            </div>
          </div>

          <div>
            <label className="block text-xs text-gray-400 mb-1">{t("common.description")}</label>
            <textarea className={inputCls} rows={2} value={form.description ?? ""}
              onChange={(e) => setForm((f) => ({ ...f, description: e.target.value }))} />
          </div>

          <div className="grid grid-cols-3 gap-4">
            <div>
              <label className="block text-xs text-gray-400 mb-1">{t("fields.category")} <span className="text-red-400">*</span></label>
              <select className={inputCls} value={form.category}
                onChange={(e) => setForm((f) => ({ ...f, category: e.target.value as ToolCategory }))}>
                {TOOL_CATEGORIES.map((c) => <option key={c} value={c}>{t(`enum.toolCategory.${c}`)}</option>)}
              </select>
            </div>
            <div>
              <label className="block text-xs text-gray-400 mb-1">{t("fields.riskLevel")} <span className="text-red-400">*</span></label>
              <select className={inputCls} value={form.riskLevel}
                onChange={(e) => setForm((f) => ({ ...f, riskLevel: e.target.value as RiskLevel }))}>
                {RISK_LEVELS.map((r) => <option key={r} value={r}>{t(`enum.riskLevel.${r}`)}</option>)}
              </select>
            </div>
            <div className="flex flex-col gap-3 pt-1">
              <label className="flex items-center gap-2 text-sm text-gray-300 cursor-pointer">
                <input type="checkbox" checked={form.requiresSecret}
                  onChange={(e) => setForm((f) => ({ ...f, requiresSecret: e.target.checked }))}
                  className="accent-indigo-500" />
                {t("fields.requiresSecret")}
              </label>
              <label className="flex items-center gap-2 text-sm text-gray-300 cursor-pointer">
                <input type="checkbox" checked={form.hitlByDefault}
                  onChange={(e) => setForm((f) => ({ ...f, hitlByDefault: e.target.checked }))}
                  className="accent-indigo-500" />
                {t("fields.hitlByDefault")}
              </label>
            </div>
          </div>

          <GatewayRoutingFields value={form} requiresSecret={form.requiresSecret} inputCls={inputCls}
            onChange={(patch) => setForm((f) => ({ ...f, ...patch }))} />

          {formError && <p className="text-xs text-red-400">{formError}</p>}

          <div className="flex justify-end">
            <button type="submit" disabled={createMutation.isPending}
              className="px-4 py-1.5 bg-indigo-600 hover:bg-indigo-500 disabled:opacity-50 text-white text-sm font-medium rounded-lg transition-colors">
              {createMutation.isPending ? t("common.registering") : t("common.register")}
            </button>
          </div>
        </form>
      )}

      {isLoading && <p className="text-sm text-gray-500">{t("common.loading")}</p>}
      {error && <p className="text-sm text-red-400">{t("common.error", { message: errorMessage(error) })}</p>}

      {tools && tools.length === 0 && !showForm && (
        <div className="text-center py-16 text-gray-500">
          <Wrench className="w-8 h-8 mx-auto mb-3 opacity-40" />
          <p className="text-sm">{t("tools.empty")}</p>
          <p className="text-xs mt-1">{t("tools.emptyHint")}</p>
        </div>
      )}

      {tools && tools.length > 0 && (
        <div className="bg-gray-900 border border-gray-800 rounded-xl overflow-hidden">
          <table className="w-full text-sm">
            <thead>
              <tr className="border-b border-gray-800">
                {(["tool", "mcpServer", "category", "risk", "secret", "hitl", "status"] as const).map((c) => t(`tools.columns.${c}`)).map((h) => (
                  <th key={h} className="text-left px-4 py-3 text-xs font-medium text-gray-500 uppercase tracking-wider">{h}</th>
                ))}
                <th className="px-4 py-3" />
              </tr>
            </thead>
            <tbody>
              {tools.map((tool: Tool) => (
                <tr key={tool.id} className={`border-b border-gray-800/50 hover:bg-gray-800/30 ${!tool.enabled ? "opacity-50" : ""}`}>
                  <td className="px-4 py-3">
                    <div className="flex items-center gap-2">
                      <Wrench className="w-3.5 h-3.5 text-gray-500 flex-shrink-0" />
                      <span className="font-medium text-white font-mono text-xs">{tool.name}</span>
                    </div>
                  </td>
                  <td className="px-4 py-3 text-xs text-gray-400 font-mono">{tool.mcpServer}</td>
                  <td className="px-4 py-3">
                    <span title={tool.category} className={`text-xs px-2 py-0.5 rounded-full ${CATEGORY_BADGE[tool.category]}`}>
                      {t(`enum.toolCategory.${tool.category}`)}
                    </span>
                  </td>
                  <td title={tool.riskLevel} className={`px-4 py-3 text-xs font-medium ${RISK_COLOR[tool.riskLevel]}`}>
                    {t(`enum.riskLevel.${tool.riskLevel}`)}
                  </td>
                  <td className="px-4 py-3 text-xs text-gray-400">{tool.requiresSecret ? t("common.yes") : t("common.no")}</td>
                  <td className="px-4 py-3 text-xs text-gray-400">{tool.hitlByDefault ? t("common.yes") : t("common.no")}</td>
                  <td className="px-4 py-3">
                    <span className={`text-xs px-2 py-0.5 rounded-full ${tool.enabled ? "bg-emerald-500/10 text-emerald-400" : "bg-red-500/10 text-red-400"}`}>
                      {tool.enabled ? t("tools.enabled") : t("tools.disabled")}
                    </span>
                  </td>
                  <td className="px-4 py-3">
                    <Link to="/tools/$toolId" params={{ toolId: tool.id }}
                      className="text-gray-500 hover:text-white transition-colors">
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
