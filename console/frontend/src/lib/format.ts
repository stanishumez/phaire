import { currentLanguage } from "./i18n";

/** Formats de date dans la langue courante (ADR-013) ; fuseau du navigateur. */
export function formatDateTime(value: string | number | Date): string {
  return new Intl.DateTimeFormat(currentLanguage(), { dateStyle: "medium", timeStyle: "short" }).format(new Date(value));
}

export function formatDate(value: string | number | Date): string {
  return new Intl.DateTimeFormat(currentLanguage(), { dateStyle: "medium" }).format(new Date(value));
}

export function formatTime(value: string | number | Date): string {
  return new Intl.DateTimeFormat(currentLanguage(), { timeStyle: "medium" }).format(new Date(value));
}

/** « il y a 5 min » / « 5 min ago », « maintenant » / « now ». */
export function formatRelative(value: string | number | Date): string {
  const rtf = new Intl.RelativeTimeFormat(currentLanguage(), { numeric: "auto", style: "short" });
  const minutes = Math.round((new Date(value).getTime() - Date.now()) / 60_000);
  if (minutes === 0) return rtf.format(0, "second");
  if (Math.abs(minutes) < 60) return rtf.format(minutes, "minute");
  const hours = Math.trunc(minutes / 60);
  if (Math.abs(hours) < 24) return rtf.format(hours, "hour");
  return rtf.format(Math.trunc(hours / 24), "day");
}
