import { afterEach, beforeEach, describe, expect, it } from "vitest";
import {
  TOKEN_COOKIE,
  TOKEN_STORAGE_KEY,
  clearToken,
  getEmailLabel,
  getToken,
  isAuthenticated,
  setToken,
} from "@/lib/auth";

describe("auth helpers", () => {
  beforeEach(() => {
    document.cookie = `${TOKEN_COOKIE}=; Path=/; Max-Age=0`;
    localStorage.clear();
  });

  afterEach(() => {
    clearToken();
  });

  it("stores token in cookie as primary auth (not localStorage)", () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, "legacy");
    setToken("abc.def.ghi", "user@example.com");
    expect(getToken()).toBe("abc.def.ghi");
    expect(document.cookie).toContain(`${TOKEN_COOKIE}=`);
    // Cookie-primary: JWT must not remain required in localStorage
    expect(localStorage.getItem(TOKEN_STORAGE_KEY)).toBeNull();
    expect(localStorage.getItem("aja_email")).toBeNull();
    expect(getEmailLabel()).toBe("user@example.com");
    expect(isAuthenticated()).toBe(true);
  });

  it("migrates legacy localStorage token into cookie", () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, "from-storage");
    document.cookie = `${TOKEN_COOKIE}=; Path=/; Max-Age=0`;
    expect(getToken()).toBe("from-storage");
    expect(localStorage.getItem(TOKEN_STORAGE_KEY)).toBeNull();
  });

  it("clears cookie and storage", () => {
    setToken("to-clear");
    clearToken();
    expect(getToken()).toBeNull();
    expect(isAuthenticated()).toBe(false);
  });

  it("rejects empty tokens", () => {
    expect(() => setToken("   ")).toThrow("Token is required");
  });
});
