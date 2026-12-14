import { Languages } from "lucide-react";
import { useTranslation } from "react-i18next";
import { LANGUAGES, LANGUAGE_NAMES, currentLanguage, setLanguage } from "../lib/i18n";

/** Bascule entre les langues prises en charge ; le libellé affiché est celui de la langue courante. */
export function LanguageToggle({ className }: { className?: string }) {
  const { t } = useTranslation();
  const lang = currentLanguage();
  const next = LANGUAGES[(LANGUAGES.indexOf(lang) + 1) % LANGUAGES.length];
  return (
    <button
      onClick={() => setLanguage(next)}
      title={t("nav.language")}
      aria-label={`${t("nav.language")}: ${LANGUAGE_NAMES[lang]}`}
      className={className}
    >
      <Languages className="w-4 h-4" aria-hidden />
      {LANGUAGE_NAMES[lang]}
    </button>
  );
}
