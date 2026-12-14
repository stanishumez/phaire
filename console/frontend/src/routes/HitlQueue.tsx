import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Clock, Check, X, AlertTriangle, Cpu } from "lucide-react";
import { useTranslation } from "react-i18next";
import { approveRequest, fetchPendingRequests, rejectRequest, type HitlRequest } from "../api/hitl";

export function HitlQueue() {
  const { t } = useTranslation();
  const qc = useQueryClient();

  const { data: requests = [], isLoading } = useQuery({
    queryKey: ["hitl", "pending"],
    queryFn: fetchPendingRequests,
    refetchInterval: 3_000,
  });

  const approveMut = useMutation({
    mutationFn: (id: string) => approveRequest(id),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["hitl"] }),
  });

  const rejectMut = useMutation({
    mutationFn: ({ id, reason }: { id: string; reason?: string }) =>
      rejectRequest(id, reason),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["hitl"] }),
  });

  return (
    <div className="p-6 max-w-5xl">
      <div className="mb-6 flex items-center justify-between">
        <div>
          <h1 className="text-lg font-semibold text-white">{t("hitl.title")}</h1>
          <p className="text-sm text-gray-500 mt-1">
            {t("hitl.subtitle")}
          </p>
        </div>
        {requests.length > 0 && (
          <span className="text-xs bg-amber-500/10 text-amber-400 border border-amber-500/20 px-2.5 py-1 rounded-full">
            {t("hitl.pending", { count: requests.length })}
          </span>
        )}
      </div>

      {isLoading ? (
        <div className="text-sm text-gray-500">{t("common.loading")}</div>
      ) : requests.length === 0 ? (
        <div className="bg-gray-900 border border-gray-800 rounded-xl p-10 text-center">
          <Clock className="w-8 h-8 text-gray-700 mx-auto mb-3" />
          <p className="text-sm text-gray-500">{t("hitl.empty")}</p>
        </div>
      ) : (
        <div className="space-y-3">
          {requests.map((r) => (
            <RequestCard
              key={r.id}
              request={r}
              onApprove={() => approveMut.mutate(r.id)}
              onReject={() => {
                const reason = prompt(t("hitl.rejectPrompt"));
                rejectMut.mutate({ id: r.id, reason: reason ?? undefined });
              }}
              isPending={approveMut.isPending || rejectMut.isPending}
            />
          ))}
        </div>
      )}
    </div>
  );
}

function RequestCard({
  request: r,
  onApprove,
  onReject,
  isPending,
}: {
  request: HitlRequest;
  onApprove: () => void;
  onReject: () => void;
  isPending: boolean;
}) {
  const { t } = useTranslation();
  const expiresAt = new Date(r.expiresAt);
  const msLeft = expiresAt.getTime() - Date.now();
  const minutesLeft = Math.max(0, Math.floor(msLeft / 60_000));
  const isUrgent = minutesLeft <= 2;

  const RISK_BADGE: Record<string, string> = {
    LOW: "bg-emerald-500/10 text-emerald-400",
    MEDIUM: "bg-amber-500/10 text-amber-400",
    HIGH: "bg-orange-500/10 text-orange-400",
    CRITICAL: "bg-red-500/10 text-red-400",
  };

  const ENV_BADGE: Record<string, string> = {
    DEV: "bg-gray-500/10 text-gray-400",
    STAGING: "bg-blue-500/10 text-blue-400",
    PRODUCTION: "bg-purple-500/10 text-purple-400",
  };

  let args: unknown;
  try {
    args = JSON.parse(r.argumentsJson);
  } catch {
    args = r.argumentsJson;
  }

  return (
    <div className="bg-gray-900 border border-gray-800 rounded-xl p-5">
      <div className="flex items-start justify-between gap-4">
        <div className="min-w-0 flex-1">
          <div className="flex items-center gap-2 flex-wrap mb-2">
            <span className="font-mono text-sm font-medium text-white bg-gray-800 px-2 py-0.5 rounded">
              {r.toolName}
            </span>
            <span className="flex items-center gap-1 text-xs text-gray-500">
              <Cpu className="w-3 h-3" />
              {r.agentServiceAccount}
            </span>
            {r.environment && (
              <span className={`text-xs px-2 py-0.5 rounded-full ${ENV_BADGE[r.environment] ?? "bg-gray-800 text-gray-400"}`}>
                {t(`enum.environment.${r.environment}`)}
              </span>
            )}
            {r.riskLevel && (
              <span className={`text-xs px-2 py-0.5 rounded-full font-medium ${RISK_BADGE[r.riskLevel] ?? "bg-gray-800 text-gray-400"}`}>
                {t(`enum.riskLevel.${r.riskLevel}`)}
              </span>
            )}
            <span
              className={`flex items-center gap-1 text-xs px-2 py-0.5 rounded-full ${
                isUrgent ? "bg-red-500/10 text-red-400" : "bg-gray-800 text-gray-400"
              }`}
            >
              {isUrgent && <AlertTriangle className="w-3 h-3" />}
              {t("hitl.expiresIn", { minutes: minutesLeft })}
            </span>
          </div>

          <pre className="text-xs text-gray-400 bg-gray-800/60 rounded-lg p-3 overflow-x-auto max-h-32">
            {JSON.stringify(args, null, 2)}
          </pre>
        </div>

        <div className="flex flex-col gap-2 flex-shrink-0">
          <button
            onClick={onApprove}
            disabled={isPending}
            className="flex items-center gap-1.5 px-3 py-1.5 bg-emerald-600 hover:bg-emerald-700 disabled:opacity-50 text-white text-xs font-medium rounded-lg transition-colors"
          >
            <Check className="w-3.5 h-3.5" />
            {t("common.approve")}
          </button>
          <button
            onClick={onReject}
            disabled={isPending}
            className="flex items-center gap-1.5 px-3 py-1.5 bg-gray-800 hover:bg-gray-700 disabled:opacity-50 text-gray-300 text-xs font-medium rounded-lg transition-colors"
          >
            <X className="w-3.5 h-3.5" />
            {t("common.reject")}
          </button>
        </div>
      </div>
    </div>
  );
}
