import { useState } from "react";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { useParams, Link } from "@tanstack/react-router";
import { ChevronLeft, Pencil, PowerOff, Power, ShieldAlert, X, Check, Cpu } from "lucide-react";
import {
  fetchTool,
  updateTool,
  disableTool,
  enableTool,
  forceHitlTool,
  fetchAgentsForTool,
  cleanRouting,
  TOOL_CATEGORIES,
  type Tool,
  type ToolCategory,
  type UpdateToolPayload,
} from "../api/tools";
import { RISK_LEVELS, type RiskLevel } from "../api/agents";
import { useTranslation } from "react-i18next";
import { useErrorMessage } from "../api/http";
import { formatDateTime } from "../lib/format";
import { GatewayRoutingFields } from "../components/GatewayRoutingFields";

const CATEGORY_BADGE: Record<ToolCategory, string> = {
  READ: "bg-blue-500/10 text-blue-400",
  WRITE: "bg-amber-500/10 text-amber-400",
  DELETE: "bg-red-500/10 text-red-400",
  EXTERNAL_CALL: "bg-purple-500/10 text-purple-400",
  ADMIN: "bg-orange-500/10 text-orange-400",
  DATA_EXPORT: "bg-cyan-500/10 text-cyan-400",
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
      <span className="text-xs text-gray-500 w-44 flex-shrink-0">{label}</span>
      <span className="text-sm text-white text-right">{value ?? <span className="text-gray-500">—</span>}</span>
    </div>
  );
}

const inputCls =
  "w-full bg-gray-800 border border-gray-700 rounded-md px-3 py-1.5 text-sm text-white placeholder-gray-600 focus:outline-none focus:border-indigo-500";

function toolToPayload(t: Tool): UpdateToolPayload {
  return {
    mcpServer: t.mcpServer,
    description: t.description ?? "",
    category: t.category,
    riskLevel: t.riskLevel,
    requiresSecret: t.requiresSecret,
    hitlByDefault: t.hitlByDefault,
    inputSchema: t.inputSchema ?? "",
    outputSchema: t.outputSchema ?? "",
    upstreamUrl: t.upstreamUrl ?? "",
    secretVaultPath: t.secretVaultPath ?? "",
    secretVaultKey: t.secretVaultKey ?? "",
    secretParamName: t.secretParamName ?? "",
  };
}

export function ToolDetailPage() {
  const { t } = useTranslation();
  const errorMessage = useErrorMessage();
  const { toolId } = useParams({ from: "/auth/tools/$toolId" });
  const qc = useQueryClient();
  const [editing, setEditing] = useState(false);
  const [form, setForm] = useState<UpdateToolPayload | null>(null);
  const [editError, setEditError] = useState<string | null>(null);

  const { data: tool, isLoading } = useQuery({
    queryKey: ["tools", toolId],
    queryFn: () => fetchTool(toolId),
  });

  const { data: agents } = useQuery({
    queryKey: ["tools", toolId, "agents"],
    queryFn: () => fetchAgentsForTool(toolId),
    enabled: !!tool,
  });

  const invalidate = () => {
    qc.invalidateQueries({ queryKey: ["tools", toolId] });
    qc.invalidateQueries({ queryKey: ["tools"] });
  };

  const updateMutation = useMutation({
    mutationFn: (payload: UpdateToolPayload) => updateTool(toolId, payload),
    onSuccess: (updated) => { qc.setQueryData(["tools", toolId], updated); invalidate(); setEditing(false); setEditError(null); },
    onError: (e: Error) => setEditError(errorMessage(e)),
  });

  const disableMutation = useMutation({ mutationFn: () => disableTool(toolId), onSuccess: (u) => { qc.setQueryData(["tools", toolId], u); invalidate(); } });
  const enableMutation = useMutation({ mutationFn: () => enableTool(toolId), onSuccess: (u) => { qc.setQueryData(["tools", toolId], u); invalidate(); } });
  const forceHitlMutation = useMutation({ mutationFn: () => forceHitlTool(toolId), onSuccess: (u) => { qc.setQueryData(["tools", toolId], u); invalidate(); } });

  function startEdit() {
    if (tool) { setForm(toolToPayload(tool)); setEditing(true); setEditError(null); }
  }

  function handleUpdate(e: React.FormEvent) {
    e.preventDefault();
    if (!form) return;
    updateMutation.mutate({
      ...form,
      inputSchema: form.inputSchema || undefined,
      outputSchema: form.outputSchema || undefined,
      ...cleanRouting(form),
    });
  }

  if (isLoading) return <div className="p-6 text-sm text-gray-500">{t("common.loading")}</div>;
  if (!tool) return <div className="p-6 text-sm text-red-400">{t("toolDetail.notFound")}</div>;

  return (
    <div className="p-6 max-w-3xl">
      <div className="mb-6">
        <Link to="/tools" className="flex items-center gap-1 text-xs text-gray-500 hover:text-gray-300 mb-4 transition-colors">
          <ChevronLeft className="w-3.5 h-3.5" /> {t("tools.title")}
        </Link>
        <div className="flex items-start justify-between">
          <div>
            <div className="flex items-center gap-3">
              <h1 className="text-lg font-semibold text-white font-mono">{tool.name}</h1>
              <span title={tool.category} className={`text-xs px-2 py-0.5 rounded-full ${CATEGORY_BADGE[tool.category]}`}>
                {t(`enum.toolCategory.${tool.category}`)}
              </span>
              {!tool.enabled && (
                <span className="text-xs px-2 py-0.5 rounded-full bg-red-500/10 text-red-400">{t("tools.disabled")}</span>
              )}
            </div>
            <p className="text-xs text-gray-500 mt-1">{tool.mcpServer}</p>
          </div>
          {!editing && (
            <div className="flex gap-2">
              <button onClick={startEdit}
                className="flex items-center gap-1.5 px-3 py-1.5 text-sm text-gray-400 hover:text-white border border-gray-700 hover:border-gray-500 rounded-lg transition-colors">
                <Pencil className="w-3.5 h-3.5" /> {t("common.edit")}
              </button>
              {!tool.hitlByDefault && (
                <button onClick={() => forceHitlMutation.mutate()} disabled={forceHitlMutation.isPending}
                  className="flex items-center gap-1.5 px-3 py-1.5 text-sm text-amber-400 border border-amber-900/50 hover:border-amber-700 rounded-lg transition-colors disabled:opacity-50">
                  <ShieldAlert className="w-3.5 h-3.5" /> {t("toolDetail.forceHitl")}
                </button>
              )}
              {tool.enabled ? (
                <button onClick={() => disableMutation.mutate()} disabled={disableMutation.isPending}
                  className="flex items-center gap-1.5 px-3 py-1.5 text-sm text-red-400 border border-red-900/50 hover:border-red-700 rounded-lg transition-colors disabled:opacity-50">
                  <PowerOff className="w-3.5 h-3.5" /> {t("toolDetail.disable")}
                </button>
              ) : (
                <button onClick={() => enableMutation.mutate()} disabled={enableMutation.isPending}
                  className="flex items-center gap-1.5 px-3 py-1.5 text-sm text-emerald-400 border border-emerald-900/50 hover:border-emerald-700 rounded-lg transition-colors disabled:opacity-50">
                  <Power className="w-3.5 h-3.5" /> {t("toolDetail.enable")}
                </button>
              )}
            </div>
          )}
        </div>
      </div>

      {!editing ? (
        <div className="space-y-4">
          <Section title={t("toolDetail.details")}>
            <Row label={t("common.description")} value={tool.description} />
            <Row label={t("fields.riskLevel")} value={<span title={tool.riskLevel}>{t(`enum.riskLevel.${tool.riskLevel}`)}</span>} />
            <Row label={t("fields.requiresSecret")} value={tool.requiresSecret ? t("common.yes") : t("common.no")} />
            <Row label={t("fields.hitlByDefault")} value={tool.hitlByDefault ? t("common.yes") : t("common.no")} />
          </Section>

          <Section title={t("toolDetail.routing")}>
            <Row label={t("toolDetail.upstream")} value={tool.upstreamUrl ?? t("toolDetail.notPublished")} />
            {tool.requiresSecret && (
              <Row label={t("toolDetail.secret")}
                value={tool.secretVaultPath ? `${tool.secretVaultPath} → ${tool.secretVaultKey} (param ${tool.secretParamName})` : undefined} />
            )}
          </Section>

          {(tool.inputSchema || tool.outputSchema) && (
            <Section title={t("toolDetail.schemas")}>
              {tool.inputSchema && (
                <div className="mb-3">
                  <p className="text-xs text-gray-500 mb-1">{t("toolDetail.input")}</p>
                  <pre className="text-xs text-gray-300 bg-gray-800 rounded p-3 overflow-auto">{tool.inputSchema}</pre>
                </div>
              )}
              {tool.outputSchema && (
                <div>
                  <p className="text-xs text-gray-500 mb-1">{t("toolDetail.output")}</p>
                  <pre className="text-xs text-gray-300 bg-gray-800 rounded p-3 overflow-auto">{tool.outputSchema}</pre>
                </div>
              )}
            </Section>
          )}

          <Section title={t("toolDetail.allowedAgents")}>
            {!agents || agents.length === 0 ? (
              <p className="text-xs text-gray-500">{t("toolDetail.noAgents")}</p>
            ) : (
              <div className="space-y-1.5">
                {agents.map((a) => (
                  <Link key={a.id} to="/agents/$agentId" params={{ agentId: a.id }}
                    className="flex items-center gap-2 text-sm text-gray-300 hover:text-white transition-colors group">
                    <Cpu className="w-3.5 h-3.5 text-gray-500 group-hover:text-gray-400" />
                    <span>{a.name}</span>
                    <span className="text-xs text-gray-500 font-mono">({a.technicalId})</span>
                    <span title={a.status} className="text-xs text-gray-500 ml-auto">{t(`enum.agentStatus.${a.status}`)}</span>
                  </Link>
                ))}
              </div>
            )}
          </Section>

          <div className="text-xs text-gray-500 pt-2">
            {t("toolDetail.timestamps", { created: formatDateTime(tool.createdAt), updated: formatDateTime(tool.updatedAt) })}
          </div>
        </div>
      ) : (
        form && (
          <form onSubmit={handleUpdate} className="space-y-4">
            <div className="flex items-center justify-between mb-2">
              <p className="text-sm font-medium text-white">{t("toolDetail.editTitle")}</p>
              <button type="button" onClick={() => setEditing(false)} className="text-gray-500 hover:text-gray-300">
                <X className="w-4 h-4" />
              </button>
            </div>

            <Section title={t("toolDetail.details")}>
              <div className="space-y-3">
                <div>
                  <label className="block text-xs text-gray-400 mb-1">{t("fields.sourceServer")}</label>
                  <input className={inputCls} value={form.mcpServer}
                    onChange={(e) => setForm((f) => f && ({ ...f, mcpServer: e.target.value }))} />
                </div>
                <div>
                  <label className="block text-xs text-gray-400 mb-1">{t("common.description")}</label>
                  <textarea className={inputCls} rows={2} value={form.description ?? ""}
                    onChange={(e) => setForm((f) => f && ({ ...f, description: e.target.value }))} />
                </div>
                <div className="grid grid-cols-2 gap-3">
                  <div>
                    <label className="block text-xs text-gray-400 mb-1">{t("fields.category")}</label>
                    <select className={inputCls} value={form.category}
                      onChange={(e) => setForm((f) => f && ({ ...f, category: e.target.value as ToolCategory }))}>
                      {TOOL_CATEGORIES.map((c) => <option key={c} value={c}>{t(`enum.toolCategory.${c}`)}</option>)}
                    </select>
                  </div>
                  <div>
                    <label className="block text-xs text-gray-400 mb-1">{t("fields.riskLevel")}</label>
                    <select className={inputCls} value={form.riskLevel}
                      onChange={(e) => setForm((f) => f && ({ ...f, riskLevel: e.target.value as RiskLevel }))}>
                      {RISK_LEVELS.map((r) => <option key={r} value={r}>{t(`enum.riskLevel.${r}`)}</option>)}
                    </select>
                  </div>
                </div>
                <div className="flex gap-6">
                  <label className="flex items-center gap-2 text-sm text-gray-300 cursor-pointer">
                    <input type="checkbox" checked={form.requiresSecret}
                      onChange={(e) => setForm((f) => f && ({ ...f, requiresSecret: e.target.checked }))}
                      className="accent-indigo-500" />
                    {t("fields.requiresSecret")}
                  </label>
                  <label className="flex items-center gap-2 text-sm text-gray-300 cursor-pointer">
                    <input type="checkbox" checked={form.hitlByDefault}
                      onChange={(e) => setForm((f) => f && ({ ...f, hitlByDefault: e.target.checked }))}
                      className="accent-indigo-500" />
                    {t("fields.hitlByDefault")}
                  </label>
                </div>
              </div>
            </Section>

            <Section title={t("toolDetail.routing")}>
              <GatewayRoutingFields value={form} requiresSecret={form.requiresSecret} inputCls={inputCls}
                onChange={(patch) => setForm((f) => f && ({ ...f, ...patch }))} />
            </Section>

            <Section title={t("toolDetail.schemasOptional")}>
              <div className="space-y-3">
                <div>
                  <label className="block text-xs text-gray-400 mb-1">{t("toolDetail.inputSchema")}</label>
                  <textarea className={inputCls} rows={3} value={form.inputSchema ?? ""}
                    onChange={(e) => setForm((f) => f && ({ ...f, inputSchema: e.target.value }))}
                    placeholder='{"type":"object","properties":{...}}' />
                </div>
                <div>
                  <label className="block text-xs text-gray-400 mb-1">{t("toolDetail.outputSchema")}</label>
                  <textarea className={inputCls} rows={3} value={form.outputSchema ?? ""}
                    onChange={(e) => setForm((f) => f && ({ ...f, outputSchema: e.target.value }))} />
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
