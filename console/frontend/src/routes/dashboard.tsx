import { useQuery } from "@tanstack/react-query";
import { Link } from "@tanstack/react-router";
import {
  Users,
  ScrollText,
  Clock,
  Wrench,
  ChevronRight,
  ShieldCheck,
  AlertTriangle,
  ArrowUpRight,
} from "lucide-react";
import { fetchPendingRequests, type HitlRequest } from "../api/hitl";
import { fetchAgents, type AgentStatus } from "../api/agents";
import { fetchTools } from "../api/tools";
import { listPolicies } from "../api/policies";
import { cn } from "../lib/utils";
import { Trans, useTranslation } from "react-i18next";
import { formatRelative, formatTime } from "../lib/format";

/* ── Chaîne de contrôle ─────────────────────────────────────────── */

function PipelineStage({
  to,
  icon: Icon,
  title,
  metric,
  label,
  loading,
  attention = false,
}: {
  to: string;
  icon: typeof Users;
  title: string;
  metric: number | undefined;
  label: string;
  loading: boolean;
  attention?: boolean;
}) {
  return (
    <Link
      to={to}
      className={cn(
        "flex-1 min-w-0 rounded-lg border p-4 transition-colors duration-150",
        attention
          ? "border-gold/40 bg-gold/5 hover:border-gold/60"
          : "border-gray-800 bg-gray-900 hover:border-gray-700",
      )}
    >
      <div className="flex items-center gap-2 mb-3">
        <Icon
          className={cn("w-4 h-4", attention ? "text-gold-fg" : "text-gray-500")}
          aria-hidden
        />
        <span className="text-xs font-medium text-gray-400">{title}</span>
        {attention && (
          <span className="ml-auto w-1.5 h-1.5 rounded-full bg-gold animate-pulse" aria-hidden />
        )}
      </div>
      {loading ? (
        <div className="h-7 w-12 rounded bg-gray-800 animate-pulse" aria-hidden />
      ) : (
        <p
          className={cn(
            "text-2xl font-semibold font-mono tabular-nums leading-none",
            attention ? "text-gold-fg" : "text-white",
          )}
        >
          {metric ?? "—"}
        </p>
      )}
      <p className="mt-1.5 text-xs text-gray-500">{label}</p>
    </Link>
  );
}

/* ── Parc d'agents ──────────────────────────────────────────────── */

const AGENT_SEGMENTS: { status: AgentStatus; dot: string; bar: string }[] = [
  { status: "PRODUCTION", dot: "bg-emerald-500", bar: "bg-emerald-500" },
  { status: "APPROVED", dot: "bg-gray-300", bar: "bg-gray-300" },
  { status: "PROPOSED", dot: "bg-gray-600", bar: "bg-gray-600" },
  { status: "SUSPENDED", dot: "bg-red-500", bar: "bg-red-500" },
];

/* ── Risque HITL ────────────────────────────────────────────────── */

function riskChip(risk?: string) {
  if (risk === "CRITICAL") return "bg-red-500/10 text-red-700 dark:text-red-400";
  if (risk === "HIGH") return "bg-orange-500/10 text-orange-700 dark:text-orange-400";
  return "bg-gray-800 text-gray-400";
}

export function DashboardPage() {
  const { t } = useTranslation();
  const hitl = useQuery({
    queryKey: ["hitl", "pending"],
    queryFn: fetchPendingRequests,
    refetchInterval: 10_000,
  });
  const agents = useQuery({
    queryKey: ["agents"],
    queryFn: fetchAgents,
    refetchInterval: 30_000,
  });
  const tools = useQuery({
    queryKey: ["tools"],
    queryFn: fetchTools,
    refetchInterval: 30_000,
  });
  const policies = useQuery({
    queryKey: ["policies"],
    queryFn: listPolicies,
    refetchInterval: 60_000,
  });

  const pending = hitl.data ?? [];
  const oldest: HitlRequest[] = [...pending]
    .sort((a, b) => a.createdAt.localeCompare(b.createdAt))
    .slice(0, 3);

  const byStatus = (s: AgentStatus) => agents.data?.filter((a) => a.status === s).length ?? 0;
  const agentTotal = agents.data?.length ?? 0;
  const segmentTotal = AGENT_SEGMENTS.reduce((n, s) => n + byStatus(s.status), 0);

  const toolsEnabled = tools.data?.filter((t) => t.enabled).length;
  const riskyEnabled =
    tools.data?.filter((t) => t.enabled && (t.riskLevel === "HIGH" || t.riskLevel === "CRITICAL"))
      .length ?? 0;

  const anyError = hitl.isError || agents.isError || tools.isError || policies.isError;
  const updatedAt = Math.max(
    hitl.dataUpdatedAt,
    agents.dataUpdatedAt,
    tools.dataUpdatedAt,
    policies.dataUpdatedAt,
  );

  return (
    <div className="p-6 lg:p-8 max-w-6xl">
      <div className="mb-8 flex flex-wrap items-baseline justify-between gap-2">
        <div>
          <h1 className="text-xl font-semibold text-white tracking-tight">{t("dashboard.title")}</h1>
          <p className="text-sm text-gray-500 mt-1">
            {t("dashboard.subtitle")}
          </p>
        </div>
        {(updatedAt > 0 || !anyError) && (
          <p className="text-[11px] font-mono tabular-nums text-gray-500">
            {updatedAt > 0
              ? t("dashboard.updatedAt", { time: formatTime(updatedAt) })
              : t("dashboard.waiting")}
          </p>
        )}
      </div>

      {anyError && (
        <div className="mb-6 flex items-center gap-3 rounded-lg border border-orange-500/30 bg-orange-500/5 px-4 py-3">
          <AlertTriangle className="w-4 h-4 text-orange-700 dark:text-orange-400 flex-shrink-0" aria-hidden />
          <p className="text-sm text-gray-300 flex-1">
            {t("dashboard.apiError")}
          </p>
          <button
            onClick={() => {
              hitl.refetch();
              agents.refetch();
              tools.refetch();
              policies.refetch();
            }}
            className="text-sm text-orange-700 hover:text-orange-800 dark:text-orange-400 dark:hover:text-orange-300 font-medium transition-colors duration-150"
          >
            {t("dashboard.retry")}
          </button>
        </div>
      )}

      {/* Chaîne de contrôle */}
      <section className="mb-8" aria-labelledby="pipeline-title">
        <div className="mb-3">
          <h2 id="pipeline-title" className="text-sm font-medium text-white">
            {t("dashboard.pipeline.title")}
          </h2>
          <p className="text-xs text-gray-500 mt-0.5">
            {t("dashboard.pipeline.description")}
          </p>
        </div>
        <div className="grid grid-cols-2 gap-2 lg:flex lg:items-stretch">
          <PipelineStage
            to="/agents"
            icon={Users}
            title={t("dashboard.pipeline.agents")}
            metric={agents.data ? byStatus("PRODUCTION") : undefined}
            label={t("dashboard.pipeline.agentsLabel", { total: agents.data ? agentTotal : "—" })}
            loading={agents.isLoading}
          />
          <ChevronRight className="hidden lg:block w-4 h-4 self-center text-gray-600 flex-shrink-0" aria-hidden />
          <PipelineStage
            to="/policies"
            icon={ScrollText}
            title={t("dashboard.pipeline.policies")}
            metric={policies.data?.length}
            label={t("dashboard.pipeline.policiesLabel")}
            loading={policies.isLoading}
          />
          <ChevronRight className="hidden lg:block w-4 h-4 self-center text-gray-600 flex-shrink-0" aria-hidden />
          <PipelineStage
            to="/hitl"
            icon={Clock}
            title={t("dashboard.pipeline.hitl")}
            metric={hitl.data ? pending.length : undefined}
            label={pending.length > 0 ? t("dashboard.pipeline.hitlPending") : t("dashboard.pipeline.hitlNone")}
            loading={hitl.isLoading}
            attention={pending.length > 0}
          />
          <ChevronRight className="hidden lg:block w-4 h-4 self-center text-gray-600 flex-shrink-0" aria-hidden />
          <PipelineStage
            to="/tools"
            icon={Wrench}
            title={t("dashboard.pipeline.tools")}
            metric={toolsEnabled}
            label={t("dashboard.pipeline.toolsLabel", { total: tools.data ? tools.data.length : "—" })}
            loading={tools.isLoading}
          />
        </div>
      </section>

      {/* Gouvernance */}
      <section className="grid grid-cols-1 lg:grid-cols-2 gap-4 mb-8">
        <div className="rounded-lg border border-gray-800 bg-gray-900 p-5 shadow-diffuse">
          <div className="flex items-baseline justify-between mb-4">
            <h2 className="text-sm font-medium text-white">{t("dashboard.fleet.title")}</h2>
            <Link
              to="/agents"
              className="text-xs text-gray-500 hover:text-brand-fg transition-colors duration-150"
            >
              {t("dashboard.fleet.manage")}
            </Link>
          </div>
          {agents.isLoading ? (
            <div className="space-y-3" aria-hidden>
              <div className="h-2 rounded-full bg-gray-800 animate-pulse" />
              <div className="h-4 w-2/3 rounded bg-gray-800 animate-pulse" />
            </div>
          ) : segmentTotal === 0 ? (
            <p className="text-sm text-gray-500">
              {t("dashboard.fleet.empty")}{" "}
              <Link to="/agents" className="text-brand-fg hover:underline">
                {t("dashboard.fleet.emptyCta")}
              </Link>
            </p>
          ) : (
            <>
              <div
                className="flex h-2 rounded-full overflow-hidden bg-gray-800"
                role="img"
                aria-label={t("dashboard.fleet.breakdown", { total: segmentTotal })}
              >
                {AGENT_SEGMENTS.map(({ status, bar }) => {
                  const n = byStatus(status);
                  return n > 0 ? (
                    <div
                      key={status}
                      className={bar}
                      style={{ width: `${(n / segmentTotal) * 100}%` }}
                    />
                  ) : null;
                })}
              </div>
              <div className="mt-3 flex flex-wrap gap-x-4 gap-y-1.5">
                {AGENT_SEGMENTS.map(({ status, dot }) => (
                  <span key={status} className="flex items-center gap-1.5 text-xs text-gray-400">
                    <span className={cn("w-1.5 h-1.5 rounded-full", dot)} aria-hidden />
                    {t(`enum.agentStatus.${status}`)}
                    <span className="font-mono tabular-nums text-gray-300">{byStatus(status)}</span>
                  </span>
                ))}
              </div>
            </>
          )}
        </div>

        <div className="rounded-lg border border-gray-800 bg-gray-900 p-5 shadow-diffuse">
          <div className="flex items-baseline justify-between mb-4">
            <h2 className="text-sm font-medium text-white">{t("dashboard.registry.title")}</h2>
            <Link
              to="/tools"
              className="text-xs text-gray-500 hover:text-brand-fg transition-colors duration-150"
            >
              {t("dashboard.registry.manage")}
            </Link>
          </div>
          {tools.isLoading ? (
            <div className="space-y-3" aria-hidden>
              <div className="h-4 w-1/2 rounded bg-gray-800 animate-pulse" />
              <div className="h-4 w-2/3 rounded bg-gray-800 animate-pulse" />
            </div>
          ) : (
            <div className="space-y-2.5">
              <p className="text-sm text-gray-400">
                <Trans
                  i18nKey="dashboard.registry.enabled"
                  count={toolsEnabled ?? 0}
                  values={{ total: tools.data?.length ?? 0 }}
                  components={{
                    num: <span className="font-mono tabular-nums text-white" />,
                    total: <span className="font-mono tabular-nums text-gray-300" />,
                  }}
                />
              </p>
              {riskyEnabled > 0 ? (
                <p className="text-sm text-orange-700 dark:text-orange-400 flex items-center gap-1.5">
                  <AlertTriangle className="w-3.5 h-3.5" aria-hidden />
                  <span>
                    <Trans
                      i18nKey="dashboard.registry.risky"
                      count={riskyEnabled}
                      components={{ num: <span className="font-mono tabular-nums" /> }}
                    />
                  </span>
                </p>
              ) : (
                <p className="text-sm text-gray-500 flex items-center gap-1.5">
                  <ShieldCheck className="w-3.5 h-3.5 text-emerald-500" aria-hidden />
                  {t("dashboard.registry.noRisky")}
                </p>
              )}
            </div>
          )}
        </div>
      </section>

      {/* File HITL */}
      <section className="mb-8" aria-labelledby="hitl-title">
        <div className="flex items-baseline justify-between mb-3">
          <h2 id="hitl-title" className="text-sm font-medium text-white">
            {t("dashboard.decisions.title")}
          </h2>
          {pending.length > 0 && (
            <Link
              to="/hitl"
              className="text-xs font-medium text-brand-fg hover:text-brand-strong transition-colors duration-150"
            >
              {t("dashboard.decisions.process", { count: pending.length })}
            </Link>
          )}
        </div>
        <div className="rounded-lg border border-gray-800 bg-gray-900 divide-y divide-gray-800 shadow-diffuse">
          {hitl.isLoading ? (
            <div className="p-4 space-y-3" aria-hidden>
              {[0, 1, 2].map((i) => (
                <div key={i} className="h-5 rounded bg-gray-800 animate-pulse" />
              ))}
            </div>
          ) : pending.length === 0 ? (
            <div className="px-5 py-8 text-center">
              <ShieldCheck className="w-5 h-5 text-emerald-500 mx-auto mb-2" aria-hidden />
              <p className="text-sm text-gray-300">{t("dashboard.decisions.none")}</p>
              <p className="text-xs text-gray-500 mt-1">
                {t("dashboard.decisions.noneHint")}
              </p>
            </div>
          ) : (
            oldest.map((req) => (
              <Link
                key={req.id}
                to="/hitl"
                className="flex items-center gap-4 px-5 py-3 hover:bg-gray-800/40 transition-colors duration-150"
              >
                <span className="font-mono text-sm text-white truncate">{req.toolName}</span>
                <span className="text-xs text-gray-500 truncate">
                  {req.agentServiceAccount}
                  {req.environment ? ` · ${t(`enum.environment.${req.environment}`)}` : ""}
                </span>
                {req.riskLevel && (
                  <span title={req.riskLevel} className={cn("text-[11px] px-1.5 py-px rounded", riskChip(req.riskLevel))}>
                    {t(`enum.riskLevel.${req.riskLevel}`)}
                  </span>
                )}
                <span className="ml-auto text-xs font-mono tabular-nums text-gray-400 flex-shrink-0">
                  {formatRelative(req.createdAt)}
                </span>
              </Link>
            ))
          )}
        </div>
      </section>

      {/* Raccourcis */}
      <nav aria-label={t("dashboard.shortcuts.label")} className="flex flex-wrap gap-x-6 gap-y-2">
        {[
          { to: "/traces", label: t("dashboard.shortcuts.traces") },
          { to: "/audit", label: t("dashboard.shortcuts.audit") },
          { to: "/dpo", label: t("dashboard.shortcuts.dpo") },
        ].map(({ to, label }) => (
          <Link
            key={to}
            to={to}
            className="flex items-center gap-1 text-sm text-gray-500 hover:text-brand-fg transition-colors duration-150"
          >
            {label}
            <ArrowUpRight className="w-3.5 h-3.5" aria-hidden />
          </Link>
        ))}
      </nav>
    </div>
  );
}
