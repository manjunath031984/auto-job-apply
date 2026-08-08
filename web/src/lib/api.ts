import { clearToken, getToken } from "@/lib/auth";
import type { ApiErrorBody } from "@/lib/types";

export class ApiError extends Error {
  readonly status: number;
  readonly code?: string;
  readonly body?: ApiErrorBody;

  constructor(message: string, status: number, body?: ApiErrorBody) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = body?.code;
    this.body = body;
  }
}

export function getApiBaseUrl(): string {
  const base = process.env.NEXT_PUBLIC_API_BASE_URL?.replace(/\/$/, "");
  return base || "http://localhost:8080/api/v1";
}

function redirectToLogin(): void {
  if (typeof window === "undefined") return;
  const next = `${window.location.pathname}${window.location.search}`;
  const target = next && next !== "/login" ? `/login?next=${encodeURIComponent(next)}` : "/login";
  if (window.location.pathname !== "/login") {
    window.location.assign(target);
  }
}

async function parseError(response: Response): Promise<ApiError> {
  let body: ApiErrorBody | undefined;
  const contentType = response.headers.get("content-type") || "";
  try {
    if (contentType.includes("application/json")) {
      body = (await response.json()) as ApiErrorBody;
    } else {
      const text = await response.text();
      if (text) {
        body = { status: response.status, message: text };
      }
    }
  } catch {
    body = undefined;
  }
  const message = body?.message || `Request failed (${response.status})`;
  return new ApiError(message, response.status, body);
}

export type ApiRequestOptions = Omit<RequestInit, "body"> & {
  body?: unknown;
  formData?: FormData;
  skipAuth?: boolean;
  redirectOn401?: boolean;
};

export async function apiFetch<T>(path: string, options: ApiRequestOptions = {}): Promise<T> {
  const {
    body,
    formData,
    skipAuth = false,
    redirectOn401 = true,
    headers: initHeaders,
    ...rest
  } = options;

  const headers = new Headers(initHeaders);
  const token = skipAuth ? null : getToken();
  if (token) {
    headers.set("Authorization", `Bearer ${token}`);
  }

  let payload: BodyInit | undefined;
  if (formData) {
    payload = formData;
  } else if (body !== undefined) {
    if (!headers.has("Content-Type")) {
      headers.set("Content-Type", "application/json");
    }
    payload = JSON.stringify(body);
  }

  const url = path.startsWith("http") ? path : `${getApiBaseUrl()}${path.startsWith("/") ? path : `/${path}`}`;

  const response = await fetch(url, {
    ...rest,
    headers,
    body: payload,
  });

  if (response.status === 401) {
    clearToken();
    if (redirectOn401) {
      redirectToLogin();
    }
    throw await parseError(response);
  }

  if (!response.ok) {
    throw await parseError(response);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const contentType = response.headers.get("content-type") || "";
  if (!contentType.includes("application/json")) {
    return undefined as T;
  }

  return (await response.json()) as T;
}
