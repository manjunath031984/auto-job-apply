import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AppShell } from "@/components/AppShell";
import * as auth from "@/lib/auth";

const replace = vi.fn();

vi.mock("next/navigation", () => ({
  usePathname: () => "/dashboard",
  useRouter: () => ({ replace, push: vi.fn() }),
}));

describe("AppShell", () => {
  beforeEach(() => {
    replace.mockReset();
    vi.spyOn(auth, "getEmailLabel").mockReturnValue("user@example.com");
    vi.spyOn(auth, "clearToken").mockImplementation(() => undefined);
  });

  it("renders primary nav links and brand", () => {
    render(
      <AppShell>
        <p>Page body</p>
      </AppShell>,
    );

    expect(screen.getByRole("link", { name: /auto job apply/i })).toHaveAttribute(
      "href",
      "/dashboard",
    );
    for (const label of [
      "Dashboard",
      "Profile",
      "Resume",
      "Jobs",
      "Applications",
      "Analytics",
      "Settings",
    ]) {
      expect(screen.getByRole("link", { name: label })).toBeInTheDocument();
    }
    expect(screen.getByText("user@example.com")).toBeInTheDocument();
    expect(screen.getByText("Page body")).toBeInTheDocument();
  });

  it("exposes a11y landmarks when present", () => {
    render(
      <AppShell>
        <h1>Content</h1>
      </AppShell>,
    );

    expect(screen.getByRole("banner")).toBeInTheDocument();
    expect(screen.getByRole("navigation", { name: /primary/i })).toBeInTheDocument();
    expect(screen.getByRole("main")).toHaveAttribute("id", "main-content");
    expect(screen.getByRole("link", { name: /skip to content/i })).toHaveAttribute(
      "href",
      "#main-content",
    );
  });

  it("marks the active nav item and logs out", async () => {
    const user = userEvent.setup();
    render(
      <AppShell>
        <p>Inside</p>
      </AppShell>,
    );

    expect(screen.getByRole("link", { name: "Dashboard" })).toHaveAttribute(
      "aria-current",
      "page",
    );

    await user.click(screen.getByRole("button", { name: /log out/i }));
    expect(auth.clearToken).toHaveBeenCalled();
    expect(replace).toHaveBeenCalledWith("/login");
  });
});
