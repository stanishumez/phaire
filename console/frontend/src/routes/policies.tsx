import { useEffect, useState } from "react";
import Editor from "@monaco-editor/react";
import { Save, RefreshCw, AlertCircle, CheckCircle } from "lucide-react";
import { useTranslation } from "react-i18next";
import { useErrorMessage } from "../api/http";
import { listPolicies, getPolicy, savePolicy, type PolicyDetail, type PolicySummary } from "../api/policies";

type SaveState = "idle" | "saving" | "saved" | "error";

export function PoliciesPage() {
  const { t } = useTranslation();
  const errorMessage = useErrorMessage();
  const [policies, setPolicies] = useState<PolicySummary[]>([]);
  const [selected, setSelected] = useState<string | null>(null);
  const [detail, setDetail] = useState<PolicyDetail | null>(null);
  const [draft, setDraft] = useState<string>("");
  const [saveState, setSaveState] = useState<SaveState>("idle");
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    listPolicies().then((list) => {
      setPolicies(list);
      if (list.length > 0) setSelected(list[0].id);
    });
  }, []);

  useEffect(() => {
    if (!selected) return;
    setLoading(true);
    setDetail(null);
    setErrorMsg(null);
    setSaveState("idle");
    getPolicy(selected)
      .then((d) => {
        setDetail(d);
        setDraft(d.content);
      })
      .catch((e) => setErrorMsg(errorMessage(e)))
      .finally(() => setLoading(false));
  }, [selected]);

  async function handleSave() {
    if (!selected || !detail) return;
    setSaveState("saving");
    setErrorMsg(null);
    try {
      const updated = await savePolicy(selected, draft);
      setDetail(updated);
      setSaveState("saved");
      setTimeout(() => setSaveState("idle"), 3000);
    } catch (e) {
      setErrorMsg(errorMessage(e));
      setSaveState("error");
    }
  }

  const isDirty = detail !== null && draft !== detail.content;

  return (
    <div className="flex flex-col h-full">
      <div className="flex items-center justify-between px-6 py-4 border-b border-gray-800 flex-shrink-0">
        <div>
          <h1 className="text-xl font-bold text-white">{t("policies.title")}</h1>
          <p className="text-xs text-gray-500 mt-0.5">
            {t("policies.subtitle")}
          </p>
        </div>
        <div className="flex items-center gap-3">
          {saveState === "saved" && (
            <span className="flex items-center gap-1.5 text-xs text-emerald-400">
              <CheckCircle className="w-3.5 h-3.5" /> {t("policies.saved")}
            </span>
          )}
          {saveState === "error" && errorMsg && (
            <span className="flex items-center gap-1.5 text-xs text-red-400">
              <AlertCircle className="w-3.5 h-3.5" /> {errorMsg}
            </span>
          )}
          <button
            onClick={handleSave}
            disabled={!isDirty || saveState === "saving"}
            className="flex items-center gap-2 px-3 py-1.5 text-sm bg-indigo-600 hover:bg-indigo-500 disabled:opacity-40 disabled:cursor-not-allowed text-white rounded-md transition-colors"
          >
            {saveState === "saving"
              ? <RefreshCw className="w-4 h-4 animate-spin" />
              : <Save className="w-4 h-4" />}
            {saveState === "saving" ? t("common.saving") : t("common.save")}
          </button>
        </div>
      </div>

      <div className="flex flex-1 overflow-hidden">
        {/* Policy list */}
        <aside className="w-56 flex-shrink-0 border-r border-gray-800 p-3 overflow-y-auto">
          <p className="text-xs text-gray-500 uppercase tracking-wider mb-2 px-2">{t("policies.list")}</p>
          {policies.map((p) => (
            <button
              key={p.id}
              onClick={() => setSelected(p.id)}
              className={`w-full text-left px-3 py-2 rounded-md text-sm transition-colors ${
                selected === p.id
                  ? "bg-indigo-500/10 text-indigo-300"
                  : "text-gray-400 hover:text-white hover:bg-gray-800/60"
              }`}
            >
              <div className="font-medium truncate">{p.label}</div>
              {p.updatedBy && (
                <div className="text-xs text-gray-500 mt-0.5 truncate">{t("policies.by", { name: p.updatedBy })}</div>
              )}
            </button>
          ))}
        </aside>

        {/* Editor */}
        <div className="flex-1 overflow-hidden">
          {loading && (
            <div className="flex items-center justify-center h-full text-gray-500 text-sm">
              {t("common.loading")}
            </div>
          )}
          {!loading && detail && (
            <Editor
              height="100%"
              defaultLanguage="plaintext"
              value={draft}
              onChange={(v) => setDraft(v ?? "")}
              theme="vs-dark"
              options={{
                fontSize: 13,
                fontFamily: "'JetBrains Mono', monospace",
                minimap: { enabled: false },
                scrollBeyondLastLine: false,
                lineNumbers: "on",
                wordWrap: "on",
                tabSize: 2,
              }}
            />
          )}
        </div>
      </div>
    </div>
  );
}
