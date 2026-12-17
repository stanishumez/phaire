import { useTranslation } from "react-i18next";
import type { GatewayRouting } from "../api/tools";

interface Props {
  value: GatewayRouting;
  requiresSecret: boolean;
  inputCls: string;
  onChange: (patch: Partial<GatewayRouting>) => void;
}

/** Routage MCP Gateway (ADR-012) : URL upstream + emplacement OpenBao du secret (jamais sa valeur). */
export function GatewayRoutingFields({ value, requiresSecret, inputCls, onChange }: Props) {
  const { t } = useTranslation();
  return (
    <div className="space-y-3">
      <div>
        <label className="block text-xs text-gray-400 mb-1">{t("routing.upstreamUrl")}</label>
        <input className={inputCls} value={value.upstreamUrl ?? ""}
          onChange={(e) => onChange({ upstreamUrl: e.target.value })}
          placeholder="http://mock-mcp-server.platform.svc.cluster.local:3200/mcp" />
        <p className="text-xs text-gray-500 mt-1">{t("routing.noUrlHint")}</p>
      </div>
      {requiresSecret && (
        <div className="grid grid-cols-3 gap-3">
          <div>
            <label className="block text-xs text-gray-400 mb-1">{t("routing.vaultPath")}</label>
            <input className={inputCls} required value={value.secretVaultPath ?? ""}
              onChange={(e) => onChange({ secretVaultPath: e.target.value })}
              placeholder="secret/data/tools/mock-db" />
          </div>
          <div>
            <label className="block text-xs text-gray-400 mb-1">{t("routing.secretKey")}</label>
            <input className={inputCls} required value={value.secretVaultKey ?? ""}
              onChange={(e) => onChange({ secretVaultKey: e.target.value })}
              placeholder="token" />
          </div>
          <div>
            <label className="block text-xs text-gray-400 mb-1">{t("routing.injectedParam")}</label>
            <input className={inputCls} required value={value.secretParamName ?? ""}
              onChange={(e) => onChange({ secretParamName: e.target.value })}
              placeholder="_auth_token" />
          </div>
        </div>
      )}
    </div>
  );
}
