import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError, apiFetch, getApiBaseUrl } from "@/lib/api";
import * as auth from "@/lib/auth";

describe("apiFetch", () => {
  beforeEach(() => {
    vi.stubGlobal("fetch", vi.fn());
    vi.spyOn(auth, "getToken").mockReturnValue("test-token");
    vi.spyOn(auth, "clearToken").mockImplementation(() => undefined);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it("uses configured API base URL", () => {
    expect(getApiBaseUrl()).toMatch(/\/api\/v1$/);
  });

  it("sends Bearer token and parses JSON", async () => {
    const fetchMock = vi.mocked(fetch);
    fetchMock.mockResolvedValue(
      new Response(JSON.stringify({ ok: true }), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      }),
    );

    const result = await apiFetch<{ ok: boolean }>("/auth/me");
    expect(result).toEqual({ ok: true });
    expect(fetchMock).toHaveBeenCalledOnce();
    const [, init] = fetchMock.mock.calls[0];
    const headers = new Headers(init?.headers);
    expect(headers.get("Authorization")).toBe("Bearer test-token");
  });

  it("throws ApiError with JSON message", async () => {
    vi.mocked(fetch).mockResolvedValue(
      new Response(JSON.stringify({ status: 400, message: "Bad payload", code: "BAD_REQUEST" }), {
        status: 400,
        headers: { "Content-Type": "application/json" },
      }),
    );

    await expect(apiFetch("/jobs")).rejects.toMatchObject({
      name: "ApiError",
      status: 400,
      message: "Bad payload",
    } satisfies Partial<ApiError>);
  });

  it("clears token and redirects on 401", async () => {
    const assign = vi.fn();
    Object.defineProperty(window, "location", {
      configurable: true,
      value: {
        pathname: "/dashboard",
        search: "",
        assign,
      },
    });

    vi.mocked(fetch).mockResolvedValue(
      new Response(JSON.stringify({ status: 401, message: "Unauthorized" }), {
        status: 401,
        headers: { "Content-Type": "application/json" },
      }),
    );

    await expect(apiFetch("/profiles/me")).rejects.toBeInstanceOf(ApiError);
    expect(auth.clearToken).toHaveBeenCalled();
    expect(assign).toHaveBeenCalledWith("/login?next=%2Fdashboard");
  });

  it("clears token on 401 but skips redirect when redirectOn401 is false", async () => {
    const assign = vi.fn();
    Object.defineProperty(window, "location", {
      configurable: true,
      value: {
        pathname: "/dashboard",
        search: "",
        assign,
      },
    });

    vi.mocked(fetch).mockResolvedValue(
      new Response(JSON.stringify({ status: 401, message: "Unauthorized" }), {
        status: 401,
        headers: { "Content-Type": "application/json" },
      }),
    );

    await expect(apiFetch("/auth/me", { redirectOn401: false })).rejects.toMatchObject({
      name: "ApiError",
      status: 401,
    });
    expect(auth.clearToken).toHaveBeenCalled();
    expect(assign).not.toHaveBeenCalled();
  });
});
