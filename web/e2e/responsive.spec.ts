import { test, expect, type Page } from "@playwright/test";

async function serverAvailable(baseURL: string): Promise<boolean> {
  try {
    const response = await fetch(baseURL, { method: "GET" });
    return response.status > 0;
  } catch {
    return false;
  }
}

async function assertLoginSmoke(page: Page) {
  await page.goto("/login");
  await expect(page.getByRole("heading", { name: /sign in/i })).toBeVisible();
  await expect(page.getByLabel(/access token/i)).toBeVisible();
  await expect(page.getByRole("button", { name: /continue/i })).toBeVisible();
}

test.describe("responsive login smoke", () => {
  test.beforeEach(async ({ baseURL }, testInfo) => {
    if (!baseURL || !(await serverAvailable(baseURL))) {
      testInfo.skip(true, "Web server not running; skipping e2e smoke tests");
    }
  });

  test("mobile viewport", async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await assertLoginSmoke(page);
  });

  test("tablet viewport", async ({ page }) => {
    await page.setViewportSize({ width: 768, height: 1024 });
    await assertLoginSmoke(page);
  });

  test("desktop viewport", async ({ page }) => {
    await page.setViewportSize({ width: 1280, height: 800 });
    await assertLoginSmoke(page);
  });
});
