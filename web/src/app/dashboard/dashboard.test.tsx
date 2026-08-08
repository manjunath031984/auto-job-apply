import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import DashboardPage from "@/app/dashboard/page";
import * as api from "@/lib/api";
import * as auth from "@/lib/auth";
import { ApiError } from "@/lib/api";

vi.mock("next/navigation", () => ({
  useRouter: () => ({ replace: vi.fn(), push: vi.fn() }),
  usePathname: () => "/dashboard",
}));

function mockDashboardApi(overrides?: {
  apps?: unknown[];
  resumes?: unknown[];
  jobCount?: number;
}) {
  const apps = overrides?.apps ?? [];
  const resumes = overrides?.resumes ?? [];
  const jobCount = overrides?.jobCount ?? 0;

  return vi.spyOn(api, "apiFetch").mockImplementation(async (path: string) => {
    if (path === "/auth/me") {
      return { id: "1", email: "me@example.com", role: "USER" };
    }
    if (path === "/applications") {
      return apps;
    }
    if (path === "/resumes") {
      return resumes;
    }
    if (path.startsWith("/jobs")) {
      return { content: [], page: 0, size: 1, totalElements: jobCount, totalPages: jobCount > 0 ? 1 : 0 };
    }
    throw new Error(`Unexpected path: ${path}`);
  });
}

describe("DashboardPage", () => {
  beforeEach(() => {
    vi.spyOn(auth, "isAuthenticated").mockReturnValue(true);
    vi.spyOn(auth, "getEmailLabel").mockReturnValue("me@example.com");
    vi.spyOn(auth, "clearToken").mockImplementation(() => undefined);
  });

  it("shows loading state while fetching", () => {
    vi.spyOn(api, "apiFetch").mockReturnValue(new Promise(() => undefined));

    render(<DashboardPage />);

    expect(screen.getByRole("status")).toHaveTextContent(/loading/i);
    expect(screen.getByRole("heading", { name: /dashboard/i })).toBeInTheDocument();
  });

  it("shows empty applications state when pipeline has no apps", async () => {
    mockDashboardApi({ apps: [], resumes: [], jobCount: 0 });

    render(<DashboardPage />);

    expect(await screen.findByText(/signed in as me@example.com/i)).toBeInTheDocument();
    expect(screen.getByText("No applications yet")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /browse jobs/i })).toHaveAttribute("href", "/jobs");
    expect(screen.getByRole("region", { name: /pipeline stats/i })).toHaveTextContent(
      /Applications\s*0/,
    );
  });

  it("shows error state and retries load", async () => {
    const user = userEvent.setup();
    const fetchMock = vi
      .spyOn(api, "apiFetch")
      .mockRejectedValueOnce(new ApiError("Dashboard unavailable", 503))
      .mockImplementation(async (path: string) => {
        if (path === "/auth/me") {
          return { id: "1", email: "me@example.com", role: "USER" };
        }
        if (path === "/applications") {
          return [
            {
              id: "app-12345678",
              userId: "1",
              jobId: "j1",
              resumeId: null,
              resumeVersionId: null,
              coverLetterId: null,
              generatedResumeId: null,
              status: "SUBMITTED",
              submittedAt: "2026-08-08T00:00:00Z",
              notes: null,
              version: 1,
              answers: [],
              statusHistory: [],
            },
          ];
        }
        if (path === "/resumes") {
          return [{ id: "r1", title: "Primary", status: "READY", primary: true }];
        }
        if (path.startsWith("/jobs")) {
          return { content: [], page: 0, size: 1, totalElements: 3, totalPages: 1 };
        }
        throw new Error(`Unexpected path: ${path}`);
      });

    render(<DashboardPage />);

    expect(await screen.findByRole("alert")).toHaveTextContent(/dashboard unavailable/i);
    await user.click(screen.getByRole("button", { name: /try again/i }));

    await waitFor(() => {
      expect(screen.getByText(/application app-1234/i)).toBeInTheDocument();
    });
    expect(fetchMock.mock.calls.length).toBeGreaterThan(4);
  });
});
