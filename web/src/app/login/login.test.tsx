import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import LoginPage from "@/app/login/page";
import * as auth from "@/lib/auth";
import * as api from "@/lib/api";

const replace = vi.fn();

vi.mock("next/navigation", () => ({
  useRouter: () => ({ replace }),
  useSearchParams: () => new URLSearchParams(),
}));

describe("LoginPage", () => {
  beforeEach(() => {
    replace.mockReset();
    vi.spyOn(auth, "setToken").mockImplementation(() => undefined);
    vi.spyOn(api, "apiFetch").mockResolvedValue({ id: "1", email: "a@b.c", role: "USER" });
  });

  it("requires an access token", async () => {
    const user = userEvent.setup();
    render(<LoginPage />);

    await user.click(screen.getByRole("button", { name: /continue/i }));

    expect(await screen.findByRole("alert")).toHaveTextContent(/access token is required/i);
    expect(auth.setToken).not.toHaveBeenCalled();
    expect(replace).not.toHaveBeenCalled();
  });

  it("stores token and navigates on success", async () => {
    const user = userEvent.setup();
    render(<LoginPage />);

    await user.type(screen.getByLabelText(/access token/i), "jwt.token.value");
    await user.type(screen.getByLabelText(/email label/i), "me@example.com");
    await user.click(screen.getByRole("button", { name: /continue/i }));

    await waitFor(() => {
      expect(auth.setToken).toHaveBeenCalledWith("jwt.token.value", "me@example.com");
      expect(replace).toHaveBeenCalledWith("/dashboard");
    });
  });
});
