import { useTranslation } from "react-i18next";

/** Erreur de l'API au format RFC 9457 : seul le `code` stable est exploité (ADR-014). */
export class ApiError extends Error {
  readonly code: string;
  readonly params: Record<string, unknown>;
  readonly status: number;

  constructor(code: string, params: Record<string, unknown>, status: number) {
    super(code);
    this.code = code;
    this.params = params;
    this.status = status;
  }
}

/** Lève une ApiError si la réponse n'est pas 2xx ; `code` vaut "internal" si le corps n'en porte pas. */
export async function ensureOk(res: Response): Promise<Response> {
  if (res.ok) return res;
  let code = "internal";
  let params: Record<string, unknown> = {};
  if (res.headers.get("content-type")?.includes("json")) {
    try {
      const body = await res.json();
      if (typeof body?.code === "string") code = body.code;
      if (body?.params && typeof body.params === "object") params = body.params;
    } catch {
      /* corps illisible : on garde "internal" */
    }
  }
  throw new ApiError(code, params, res.status);
}

/** Traduit une erreur en message affichable : `errors.<code>` si connu, sinon `errors.internal`. */
export function useErrorMessage() {
  const { t, i18n } = useTranslation();
  return (e: unknown): string => {
    if (e instanceof ApiError && i18n.exists(`errors.${e.code}`)) {
      // Clé dynamique : le typage statique des clés ne peut pas s'appliquer ici.
      const translate = t as unknown as (key: string, options?: object) => string;
      return translate(`errors.${e.code}`, e.params);
    }
    return t("errors.internal");
  };
}
