import { useState } from "react";
import { AlertTriangle, ShieldOff, CheckCircle } from "lucide-react";
import { useTranslation } from "react-i18next";
import { activateKillSwitch, type KillSwitchResult } from "../api/kill-switch";
import { useErrorMessage } from "../api/http";

export function KillSwitchPage() {
  const { t } = useTranslation();
  const errorMessage = useErrorMessage();
  const [confirming, setConfirming] = useState(false);
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<KillSwitchResult | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function handleActivate() {
    setLoading(true);
    setError(null);
    try {
      const r = await activateKillSwitch();
      setResult(r);
      setConfirming(false);
    } catch (e: unknown) {
      setError(errorMessage(e));
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="p-8 max-w-2xl mx-auto">
      <div className="flex items-center gap-3 mb-8">
        <ShieldOff className="w-7 h-7 text-red-400" />
        <div>
          <h1 className="text-2xl font-bold text-white">{t("killSwitch.title")}</h1>
          <p className="text-sm text-gray-400">{t("killSwitch.subtitle")}</p>
        </div>
      </div>

      {result ? (
        <div className="bg-green-950/40 border border-green-800 rounded-xl p-6">
          <div className="flex items-center gap-3 mb-4">
            <CheckCircle className="w-6 h-6 text-green-400" />
            <span className="text-green-300 font-semibold text-lg">{t("killSwitch.activated")}</span>
          </div>
          <div className="grid grid-cols-2 gap-4">
            <div className="bg-gray-900/60 rounded-lg p-4 text-center">
              <p className="text-3xl font-bold text-red-400">{result.suspendedAgents}</p>
              <p className="text-sm text-gray-400 mt-1">{t("killSwitch.agentsSuspended", { count: result.suspendedAgents })}</p>
            </div>
            <div className="bg-gray-900/60 rounded-lg p-4 text-center">
              <p className="text-3xl font-bold text-orange-400">{result.disabledTools}</p>
              <p className="text-sm text-gray-400 mt-1">{t("killSwitch.toolsDisabled", { count: result.disabledTools })}</p>
            </div>
          </div>
          <p className="text-xs text-gray-500 mt-4">
            {t("killSwitch.resumeHint")}
          </p>
        </div>
      ) : (
        <div className="bg-red-950/30 border border-red-900 rounded-xl p-6">
          <div className="flex items-start gap-3 mb-6">
            <AlertTriangle className="w-5 h-5 text-red-400 flex-shrink-0 mt-0.5" />
            <div className="text-sm text-red-300 space-y-1">
              <p className="font-semibold">{t("killSwitch.warningTitle")}</p>
              <p className="text-red-400/80">
                {t("killSwitch.warningBody")}
              </p>
            </div>
          </div>

          {error && (
            <p className="text-sm text-red-400 bg-red-950/60 rounded-md px-3 py-2 mb-4">{error}</p>
          )}

          {!confirming ? (
            <button
              onClick={() => setConfirming(true)}
              className="flex items-center gap-2 px-5 py-2.5 bg-red-700 hover:bg-red-600 text-white font-semibold rounded-lg transition-colors"
            >
              <ShieldOff className="w-4 h-4" />
              {t("killSwitch.activate")}
            </button>
          ) : (
            <div className="space-y-3">
              <p className="text-sm font-semibold text-red-300">{t("killSwitch.confirmQuestion")}</p>
              <div className="flex gap-3">
                <button
                  onClick={handleActivate}
                  disabled={loading}
                  className="flex items-center gap-2 px-5 py-2.5 bg-red-600 hover:bg-red-500 disabled:opacity-60 text-white font-bold rounded-lg transition-colors"
                >
                  {loading ? t("killSwitch.activating") : t("common.confirm")}
                </button>
                <button
                  onClick={() => setConfirming(false)}
                  disabled={loading}
                  className="px-5 py-2.5 bg-gray-700 hover:bg-gray-600 disabled:opacity-60 text-gray-200 rounded-lg transition-colors"
                >
                  {t("common.cancel")}
                </button>
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
