import { useState } from "react";
import { Download, Clock, Users } from "lucide-react";
import { useTranslation } from "react-i18next";
import { downloadAuditCsv } from "../api/audit";
import { useErrorMessage } from "../api/http";

function todayIso() {
  return new Date().toISOString().slice(0, 10);
}

function thirtyDaysAgoIso() {
  const d = new Date();
  d.setDate(d.getDate() - 30);
  return d.toISOString().slice(0, 10);
}

interface ExportCardProps {
  icon: typeof Clock;
  title: string;
  description: string;
  type: "hitl" | "agents";
  from: string;
  to: string;
}

function ExportCard({ icon: Icon, title, description, type, from, to }: ExportCardProps) {
  const { t } = useTranslation();
  const errorMessage = useErrorMessage();
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleDownload() {
    setError(null);
    setLoading(true);
    try {
      await downloadAuditCsv(type, from, to);
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="bg-gray-900 border border-gray-800 rounded-lg p-6 flex flex-col gap-4">
      <div className="flex items-center gap-3">
        <div className="p-2 bg-indigo-500/10 rounded-md">
          <Icon className="w-5 h-5 text-indigo-400" />
        </div>
        <div>
          <h3 className="text-sm font-semibold text-white">{title}</h3>
          <p className="text-xs text-gray-500 mt-0.5">{description}</p>
        </div>
      </div>
      {error && <p className="text-xs text-red-400">{error}</p>}
      <button
        onClick={handleDownload}
        disabled={loading || !from || !to}
        className="flex items-center justify-center gap-2 px-4 py-2 text-sm bg-indigo-600 hover:bg-indigo-500 disabled:opacity-50 disabled:cursor-not-allowed text-white rounded-md transition-colors"
      >
        <Download className="w-4 h-4" />
        {loading ? t("audit.generating") : t("audit.download")}
      </button>
    </div>
  );
}

export function AuditPage() {
  const { t } = useTranslation();
  const [from, setFrom] = useState(thirtyDaysAgoIso());
  const [to, setTo] = useState(todayIso());

  return (
    <div className="p-6 max-w-2xl">
      <h1 className="text-xl font-bold text-white mb-1">{t("audit.title")}</h1>
      <p className="text-sm text-gray-500 mb-6">
        {t("audit.subtitle")}
      </p>

      <div className="bg-gray-900 border border-gray-800 rounded-lg p-4 mb-6 flex flex-col sm:flex-row gap-4">
        <div className="flex flex-col gap-1 flex-1">
          <label className="text-xs text-gray-400">{t("audit.from")}</label>
          <input
            type="date"
            value={from}
            max={to}
            onChange={(e) => setFrom(e.target.value)}
            className="px-3 py-2 bg-gray-800 border border-gray-700 rounded-md text-sm text-white focus:outline-none focus:border-indigo-500"
          />
        </div>
        <div className="flex flex-col gap-1 flex-1">
          <label className="text-xs text-gray-400">{t("audit.to")}</label>
          <input
            type="date"
            value={to}
            min={from}
            max={todayIso()}
            onChange={(e) => setTo(e.target.value)}
            className="px-3 py-2 bg-gray-800 border border-gray-700 rounded-md text-sm text-white focus:outline-none focus:border-indigo-500"
          />
        </div>
      </div>

      <div className="grid gap-4 sm:grid-cols-2">
        <ExportCard
          icon={Clock}
          title={t("audit.hitlTitle")}
          description={t("audit.hitlDescription")}
          type="hitl"
          from={from}
          to={to}
        />
        <ExportCard
          icon={Users}
          title={t("audit.agentsTitle")}
          description={t("audit.agentsDescription")}
          type="agents"
          from={from}
          to={to}
        />
      </div>
    </div>
  );
}
