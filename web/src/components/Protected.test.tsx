import { render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { Protected } from "@/components/Protected";
import * as auth from "@/lib/auth";

const replace = vi.fn();

vi.mock("next/navigation", () => ({
  useRouter: () => ({ replace }),
  usePathname: () => "/dashboard",
}));

describe("Protected", () => {
  beforeEach(() => {
    replace.mockReset();
  });

  it("redirects unauthenticated users to login", async () => {
    vi.spyOn(auth, "isAuthenticated").mockReturnValue(false);
    render(
      <Protected>
        <p>Secret</p>
      </Protected>,
    );

    await waitFor(() => {
      expect(replace).toHaveBeenCalledWith("/login?next=%2Fdashboard");
    });
    expect(screen.queryByText("Secret")).not.toBeInTheDocument();
  });

  it("renders children when authenticated", async () => {
    vi.spyOn(auth, "isAuthenticated").mockReturnValue(true);
    render(
      <Protected>
        <p>Secret</p>
      </Protected>,
    );

    expect(await screen.findByText("Secret")).toBeInTheDocument();
    expect(replace).not.toHaveBeenCalled();
  });
});
