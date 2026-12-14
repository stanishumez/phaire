import { useState } from "react";
import { useNavigate } from "@tanstack/react-router";
import { Shield, Fingerprint, Loader2 } from "lucide-react";
import { useTranslation } from "react-i18next";
import { loginWithPasskey, saveTokens } from "../lib/auth";
import { LanguageToggle } from "../components/LanguageToggle";

/*
 * Page de connexion — seule page illustrée (cf. docs/design-system.md).
 * Le fond paper art impose le monde papier quel que soit le thème :
 * les couleurs sont volontairement littérales, pas thémées.
 */
export function LoginPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const [loading, setLoading] = useState(false);
  const [failed, setFailed] = useState(false);

  async function handleLogin() {
    setLoading(true);
    setFailed(false);
    try {
      const { accessToken, refreshToken } = await loginWithPasskey();
      saveTokens(accessToken, refreshToken);
      navigate({ to: "/" });
    } catch (e) {
      console.warn("passkey login failed", e);
      setFailed(true);
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="relative min-h-screen flex items-center justify-center p-4 bg-[#f7f4f1]">
      <picture aria-hidden className="absolute inset-0 select-none">
        <source media="(orientation: portrait)" type="image/avif" srcSet="/bg-portrait.avif" />
        <source media="(orientation: portrait)" srcSet="/bg-portrait.png" />
        <source type="image/avif" srcSet="/bg-landscape.avif" />
        <img
          src="/bg-landscape.png"
          alt=""
          className="w-full h-full object-cover"
          draggable={false}
        />
      </picture>

      <div className="relative w-full max-w-sm">
        <div className="flex flex-col items-center mb-8">
          <div className="w-12 h-12 rounded-xl bg-[#ffffff]/85 border border-[#e6e2df] shadow-diffuse flex items-center justify-center mb-4">
            <Shield className="w-6 h-6 text-[#625fa1]" aria-hidden />
          </div>
          <h1 className="text-xl font-semibold text-[#20233a] tracking-tight">Phaire</h1>
          <p className="text-sm text-[#646a7e] mt-1">{t("login.tagline")}</p>
        </div>

        <div className="bg-[#ffffff] border border-[#e6e2df] rounded-xl p-6 shadow-diffuse">
          <h2 className="text-sm font-medium text-[#20233a] mb-4 text-center">
            {t("login.title")}
          </h2>

          {failed && (
            <div className="mb-4 px-3 py-2 bg-[#b5484d]/10 border border-[#b5484d]/25 rounded-md text-sm text-[#9e3a40]">
              {t("login.failed")}
            </div>
          )}

          <button
            onClick={handleLogin}
            disabled={loading}
            className="w-full flex items-center justify-center gap-2 px-4 py-2.5 bg-[#625fa1] hover:bg-[#514d90] disabled:opacity-50 disabled:cursor-not-allowed text-[#ffffff] text-sm font-medium rounded-lg transition-colors duration-150"
          >
            {loading ? (
              <Loader2 className="w-4 h-4 animate-spin" aria-hidden />
            ) : (
              <Fingerprint className="w-4 h-4" aria-hidden />
            )}
            {loading ? t("login.authenticating") : t("login.signIn")}
          </button>

          <p className="mt-4 text-xs text-[#646a7e] text-center">
            {t("login.noPassword")}
          </p>
        </div>

        <div className="mt-4 flex justify-center">
          <LanguageToggle className="flex items-center gap-2 px-3 py-1.5 text-xs text-[#646a7e] hover:text-[#20233a] rounded-md transition-colors duration-150" />
        </div>
      </div>
    </div>
  );
}
