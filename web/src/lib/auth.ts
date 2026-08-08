export const TOKEN_COOKIE = "aja_token";
export const EMAIL_COOKIE = "aja_email";
export const TOKEN_STORAGE_KEY = "aja_token";
export const EMAIL_STORAGE_KEY = "aja_email";

const TOKEN_MAX_AGE_DAYS = 7;

function canUseDom(): boolean {
  return typeof window !== "undefined" && typeof document !== "undefined";
}

function readCookie(name: string): string | null {
  if (!canUseDom()) return null;
  const match = document.cookie
    .split(";")
    .map((part) => part.trim())
    .find((part) => part.startsWith(`${name}=`));
  if (!match) return null;
  const value = match.slice(name.length + 1);
  try {
    return decodeURIComponent(value);
  } catch {
    return value;
  }
}

function writeCookie(name: string, value: string, maxAgeDays = TOKEN_MAX_AGE_DAYS): void {
  if (!canUseDom()) return;
  const maxAge = maxAgeDays * 24 * 60 * 60;
  const secure =
    typeof window !== "undefined" && window.location.protocol === "https:"
      ? "; Secure"
      : "";
  document.cookie = `${name}=${encodeURIComponent(value)}; Path=/; Max-Age=${maxAge}; SameSite=Lax${secure}`;
}

function clearCookie(name: string): void {
  if (!canUseDom()) return;
  document.cookie = `${name}=; Path=/; Max-Age=0; SameSite=Lax`;
}

/** Prefer cookie; migrate legacy localStorage tokens once then clear them. */
export function getToken(): string | null {
  const fromCookie = readCookie(TOKEN_COOKIE);
  if (fromCookie) return fromCookie;
  if (!canUseDom()) return null;
  try {
    const legacy = localStorage.getItem(TOKEN_STORAGE_KEY);
    if (legacy) {
      writeCookie(TOKEN_COOKIE, legacy);
      localStorage.removeItem(TOKEN_STORAGE_KEY);
      return legacy;
    }
  } catch {
    // ignore
  }
  return null;
}

export function getEmailLabel(): string | null {
  const fromCookie = readCookie(EMAIL_COOKIE);
  if (fromCookie) return fromCookie;
  if (!canUseDom()) return null;
  try {
    const legacy = localStorage.getItem(EMAIL_STORAGE_KEY);
    if (legacy) {
      writeCookie(EMAIL_COOKIE, legacy);
      localStorage.removeItem(EMAIL_STORAGE_KEY);
      return legacy;
    }
  } catch {
    // ignore
  }
  return null;
}

export function setToken(token: string, email?: string): void {
  const trimmed = token.trim();
  if (!trimmed) {
    throw new Error("Token is required");
  }
  writeCookie(TOKEN_COOKIE, trimmed);
  if (canUseDom()) {
    try {
      localStorage.removeItem(TOKEN_STORAGE_KEY);
    } catch {
      // ignore
    }
  }
  if (email && email.trim()) {
    const label = email.trim();
    writeCookie(EMAIL_COOKIE, label);
    if (canUseDom()) {
      try {
        localStorage.removeItem(EMAIL_STORAGE_KEY);
      } catch {
        // ignore
      }
    }
  }
}

export function clearToken(): void {
  clearCookie(TOKEN_COOKIE);
  clearCookie(EMAIL_COOKIE);
  if (!canUseDom()) return;
  try {
    localStorage.removeItem(TOKEN_STORAGE_KEY);
    localStorage.removeItem(EMAIL_STORAGE_KEY);
  } catch {
    // ignore
  }
}

export function isAuthenticated(): boolean {
  return Boolean(getToken());
}
