import { test, expect } from "@playwright/test";

async function serverAvailable(baseURL: string): Promise<boolean> {
  try {
    const response = await fetch(baseURL, { method: "GET" });
    return response.status > 0;
  } catch {
    return false;
  }
}

test.describe("critical smoke", () => {
  test.beforeEach(async ({ baseURL }, testInfo) => {
    if (!baseURL || !(await serverAvailable(baseURL))) {
      testInfo.skip(true, "Web server not running; skipping e2e smoke tests");
    }
  });

  test("login page renders", async ({ page }) => {
    await page.goto("/login");
    await expect(page.getByRole("heading", { name: /sign in/i })).toBeVisible();
    await expect(page.getByLabel(/access token/i)).toBeVisible();
  });

  test("protected route redirects to login", async ({ page }) => {
    await page.context().clearCookies();
    await page.goto("/dashboard");
    await expect(page).toHaveURL(/\/login/);
    await expect(page.getByRole("heading", { name: /sign in/i })).toBeVisible();
  });
});
