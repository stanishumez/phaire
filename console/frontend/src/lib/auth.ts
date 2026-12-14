import {
  startRegistration,
  startAuthentication,
} from "@simplewebauthn/browser";

const API = "/api/auth";

export async function registerPasskey(): Promise<void> {
  const options = await fetch(`${API}/webauthn/register/options`).then((r) => r.json());
  const credential = await startRegistration({ optionsJSON: options });
  await fetch(`${API}/webauthn/register`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(credential),
  });
}

export async function loginWithPasskey(): Promise<{ accessToken: string; refreshToken: string }> {
  // Forces XSRF-TOKEN cookie creation and returns the XOR-encoded value for X-XSRF-TOKEN headers.
  // Spring Security uses XorCsrfTokenRequestAttributeHandler: the cookie has the raw UUID, but
  // the header must carry the XOR-encoded token returned here (not the raw cookie value).
  const { token: csrf } = await fetch(`${API}/csrf`).then((r) => r.json());

  const options = await fetch("/webauthn/authenticate/options", {
    method: "POST",
    headers: { "X-XSRF-TOKEN": csrf },
  }).then((r) => {
    if (!r.ok) throw new Error(`Options failed: ${r.status}`);
    return r.json();
  });

  const credential = await startAuthentication({ optionsJSON: options });

  const authRes = await fetch("/login/webauthn", {
    method: "POST",
    headers: { "Content-Type": "application/json", "X-XSRF-TOKEN": csrf },
    body: JSON.stringify(credential),
  });
  if (!authRes.ok) throw new Error("WebAuthn authentication failed");

  const tokenRes = await fetch(`${API}/token`);
  if (!tokenRes.ok) throw new Error("Session exchange failed");
  return tokenRes.json();
}

export async function refreshTokens(
  refreshToken: string,
): Promise<{ accessToken: string; refreshToken: string }> {
  const res = await fetch(`${API}/refresh`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ refreshToken }),
  });
  if (!res.ok) throw new Error("Token refresh failed");
  return res.json();
}

export function getAccessToken(): string | null {
  return sessionStorage.getItem("access_token");
}

export function saveTokens(accessToken: string, refreshToken: string): void {
  sessionStorage.setItem("access_token", accessToken);
  localStorage.setItem("refresh_token", refreshToken);
}

export function clearTokens(): void {
  sessionStorage.removeItem("access_token");
  localStorage.removeItem("refresh_token");
}
