import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { axe } from "vitest-axe";
import { EmptyState, ErrorState, LoadingState } from "@/components/StateViews";

describe("StateViews", () => {
  it("renders loading state accessibly", async () => {
    const { container } = render(<LoadingState title="Loading jobs" message="Fetching…" />);
    expect(screen.getByRole("status")).toHaveTextContent("Loading jobs");
    expect(await axe(container)).toHaveNoViolations();
  });

  it("renders error state with retry", async () => {
    const { container } = render(
      <ErrorState title="Failed" message="Network down" onRetry={() => undefined} />,
    );
    expect(screen.getByRole("alert")).toHaveTextContent("Network down");
    expect(screen.getByRole("button", { name: /try again/i })).toBeInTheDocument();
    expect(await axe(container)).toHaveNoViolations();
  });

  it("renders empty state", async () => {
    const { container } = render(<EmptyState title="No jobs" message="Try discovery" />);
    expect(screen.getByText("No jobs")).toBeInTheDocument();
    expect(await axe(container)).toHaveNoViolations();
  });
});
