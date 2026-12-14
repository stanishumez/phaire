import { Link, Outlet, useNavigate, useRouterState } from "@tanstack/react-router";
import { useQuery } from "@tanstack/react-query";
import {
  LayoutDashboard,
  Users,
  Clock,
  Activity,
  LogOut,
  Shield,
  Wrench,
  Sun,
  Moon,
  Monitor,
  FileDown,
  ScrollText,
  ShieldOff,
  UserCheck,
} from "lucide-react";
import { cn } from "../lib/utils";
import { clearTokens } from "../lib/auth";
import { fetchPendingRequests } from "../api/hitl";
import { useTheme, type Theme } from "../lib/theme";
import { useTranslation } from "react-i18next";
import { LanguageToggle } from "./LanguageToggle";

// Libellé du déploiement en pied de menu, fixé au build (VITE_DEPLOYMENT_LABEL) ; masqué si absent.
const DEPLOYMENT_LABEL: string | undefined = import.meta.env.VITE_DEPLOYMENT_LABEL;

const navGroups = [
  {
    label: "nav.supervision",
    items: [
      { to: "/", label: "nav.overview", icon: LayoutDashboard, exact: true },
      { to: "/hitl", label: "nav.hitlQueue", icon: Clock, exact: false, hitlBadge: true },
      { to: "/traces", label: "nav.traces", icon: Activity, exact: false },
    ],
  },
  {
    label: "nav.governance",
    items: [
      { to: "/agents", label: "nav.agents", icon: Users, exact: false },
      { to: "/tools", label: "nav.tools", icon: Wrench, exact: false },
      { to: "/policies", label: "nav.policies", icon: ScrollText, exact: false },
    ],
  },
  {
    label: "nav.compliance",
    items: [
      { to: "/audit", label: "nav.audit", icon: FileDown, exact: false },
      { to: "/dpo", label: "nav.dpo", icon: UserCheck, exact: false },
    ],
  },
] as const;

const THEME_CYCLE: Record<Theme, Theme> = { system: "light", light: "dark", dark: "system" };
const THEME_ICON: Record<Theme, typeof Sun> = { system: Monitor, light: Sun, dark: Moon };

function ThemeToggle() {
  const { t } = useTranslation();
  const { theme, setTheme } = useTheme();
  const Icon = THEME_ICON[theme];
  const name = t(`nav.themes.${theme}`);
  return (
    <button
      onClick={() => setTheme(THEME_CYCLE[theme])}
      title={t("nav.theme", { name })}
      className="flex items-center gap-3 w-full px-3 py-2 text-sm text-gray-500 hover:text-gray-300 rounded-md hover:bg-gray-800/60 transition-colors duration-150"
    >
      <Icon className="w-4 h-4" />
      {name}
    </button>
  );
}

export function AppLayout() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const location = useRouterState({ select: (s) => s.location });

  const { data: pending = [] } = useQuery({
    queryKey: ["hitl", "pending"],
    queryFn: fetchPendingRequests,
    refetchInterval: 15_000,
  });

  async function handleLogout() {
    try { await fetch("/logout", { method: "POST" }); } catch { /* ignore network errors */ }
    clearTokens();
    navigate({ to: "/login" });
  }

  const killSwitchActive = location.pathname.startsWith("/kill-switch");

  return (
    <div className="flex h-screen bg-gray-950 text-gray-100 overflow-hidden">
      <aside className="w-60 flex-shrink-0 border-r border-gray-800 flex flex-col bg-gray-950">
        <div className="px-4 py-4 border-b border-gray-800 flex items-center gap-2.5">
          <div className="w-8 h-8 rounded-lg bg-brand/10 flex items-center justify-center">
            <Shield className="w-4.5 h-4.5 text-brand-fg" aria-hidden />
          </div>
          <div className="leading-tight">
            <p className="text-sm font-semibold text-white tracking-tight">Phaire</p>
            <p className="text-[11px] text-gray-500">{t("nav.tagline")}</p>
          </div>
        </div>

        <nav className="flex-1 px-3 py-4 space-y-5 overflow-y-auto">
          {navGroups.map(({ label, items }) => (
            <div key={label}>
              <p className="px-3 mb-1.5 text-[11px] font-medium text-gray-500">
                {t(label)}
              </p>
              <div className="space-y-0.5">
                {items.map(({ to, label: itemLabel, icon: Icon, exact, ...item }) => {
                  const isActive = exact
                    ? location.pathname === to
                    : location.pathname.startsWith(to);
                  const showHitl = "hitlBadge" in item && pending.length > 0;
                  return (
                    <Link
                      key={to}
                      to={to}
                      aria-current={isActive ? "page" : undefined}
                      className={cn(
                        "flex items-center gap-3 px-3 py-2 text-sm rounded-md transition-colors duration-150",
                        isActive
                          ? "bg-brand/10 text-brand-fg font-medium"
                          : "text-gray-400 hover:text-white hover:bg-gray-800/60",
                      )}
                    >
                      <Icon className="w-4 h-4 flex-shrink-0" aria-hidden />
                      <span className="flex-1">{t(itemLabel)}</span>
                      {showHitl && (
                        <span className="text-[11px] font-mono tabular-nums px-1.5 py-px rounded bg-gold/15 text-gold-fg">
                          {pending.length}
                        </span>
                      )}
                    </Link>
                  );
                })}
              </div>
            </div>
          ))}
        </nav>

        <div className="px-3 py-2 border-t border-gray-800">
          <Link
            to="/kill-switch"
            aria-current={killSwitchActive ? "page" : undefined}
            className={cn(
              "flex items-center gap-3 px-3 py-2 text-sm rounded-md transition-colors duration-150",
              killSwitchActive
                ? "bg-red-500/10 text-red-700 dark:text-red-300"
                : "text-red-600 dark:text-red-500/80 hover:text-red-700 dark:hover:text-red-400 hover:bg-red-500/5 dark:hover:bg-red-900/20",
            )}
          >
            <ShieldOff className="w-4 h-4 flex-shrink-0" aria-hidden />
            {t("nav.killSwitch")}
          </Link>
        </div>

        <div className="p-3 border-t border-gray-800 space-y-1">
          <ThemeToggle />
          <LanguageToggle className="flex items-center gap-3 w-full px-3 py-2 text-sm text-gray-500 hover:text-gray-300 rounded-md hover:bg-gray-800/60 transition-colors duration-150" />
          <button
            onClick={handleLogout}
            className="flex items-center gap-3 w-full px-3 py-2 text-sm text-gray-500 hover:text-gray-300 rounded-md hover:bg-gray-800/60 transition-colors duration-150"
          >
            <LogOut className="w-4 h-4" />
            {t("nav.signOut")}
          </button>
          {DEPLOYMENT_LABEL && (
            <p className="px-3 pt-1.5 text-[11px] font-mono text-gray-500 flex items-center gap-1.5">
              <span className="w-1.5 h-1.5 rounded-full bg-emerald-500" aria-hidden />
              {DEPLOYMENT_LABEL}
            </p>
          )}
        </div>
      </aside>

      <main className="flex-1 overflow-auto">
        <Outlet />
      </main>
    </div>
  );
}
