import { Activity, ExternalLink } from "lucide-react";
import { useTranslation } from "react-i18next";

// Fixée au build : VITE_LANGFUSE_URL (Dockerfile, --build-arg).
const LANGFUSE_URL: string = import.meta.env.VITE_LANGFUSE_URL ?? "http://localhost:3000";

export function TracesPage() {
  const { t } = useTranslation();
  return (
    <div className="p-6 max-w-3xl">
      <div className="mb-6">
        <h1 className="text-lg font-semibold text-white">{t("nav.traces")}</h1>
        <p className="text-sm text-gray-500 mt-1">
          {t("traces.subtitle")}
        </p>
      </div>

      <div className="bg-gray-900 border border-gray-800 rounded-xl p-6">
        <div className="flex items-center gap-3 mb-4">
          <div className="w-10 h-10 rounded-lg bg-violet-500/10 flex items-center justify-center">
            <Activity className="w-5 h-5 text-violet-400" />
          </div>
          <div>
            <h2 className="font-medium text-white text-sm">Langfuse</h2>
            <p className="text-xs text-gray-500">Self-hosted · namespace platform</p>
          </div>
        </div>

        <p className="text-sm text-gray-400 mb-5">
          {t("traces.description")}
        </p>

        <div className="space-y-3 mb-5">
          <div className="flex items-center gap-2 text-xs text-gray-500">
            <span className="w-2 h-2 rounded-full bg-emerald-500"></span>
            {t("traces.llm")}
          </div>
          <div className="flex items-center gap-2 text-xs text-gray-500">
            <span className="w-2 h-2 rounded-full bg-indigo-500"></span>
            {t("traces.mcp")}
          </div>
          <div className="flex items-center gap-2 text-xs text-gray-500">
            <span className="w-2 h-2 rounded-full bg-amber-500"></span>
            {t("traces.hitl")}
          </div>
        </div>

        <div className="border-t border-gray-800 pt-4">
          <a
            href={LANGFUSE_URL}
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex items-center gap-2 px-4 py-2 bg-violet-600 hover:bg-violet-500 text-white text-sm font-medium rounded-lg transition-colors"
          >
            <ExternalLink className="w-4 h-4" />
            {t("traces.open")}
          </a>
        </div>
      </div>
    </div>
  );
}
