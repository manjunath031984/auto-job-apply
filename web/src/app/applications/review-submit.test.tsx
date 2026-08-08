import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { ApplicationReviewForm } from "@/components/ApplicationReviewForm";
import type { Application } from "@/lib/types";

const baseApp: Application = {
  id: "app-1",
  userId: "user-1",
  jobId: "job-1",
  resumeId: null,
  resumeVersionId: null,
  coverLetterId: null,
  generatedResumeId: null,
  status: "USER_REVIEW",
  submittedAt: null,
  notes: null,
  version: 1,
  answers: [],
  statusHistory: [],
};

describe("Application review submit confirmation", () => {
  it("blocks SUBMITTED without explicit confirmation", async () => {
    const user = userEvent.setup();
    const onSubmitStatus = vi.fn().mockResolvedValue(undefined);

    render(<ApplicationReviewForm application={baseApp} onSubmitStatus={onSubmitStatus} />);

    await user.selectOptions(screen.getByLabelText(/^status$/i), "SUBMITTED");
    await user.click(screen.getByRole("button", { name: /update status/i }));

    expect(await screen.findByRole("alert")).toHaveTextContent(/confirm submission/i);
    expect(onSubmitStatus).not.toHaveBeenCalled();
  });

  it("sends confirmSubmit=true after checkbox confirmation", async () => {
    const user = userEvent.setup();
    const onSubmitStatus = vi.fn().mockResolvedValue(undefined);

    render(<ApplicationReviewForm application={baseApp} onSubmitStatus={onSubmitStatus} />);

    await user.selectOptions(screen.getByLabelText(/^status$/i), "SUBMITTED");
    await user.click(screen.getByLabelText(/i confirm i want to submit/i));
    await user.click(screen.getByRole("button", { name: /update status/i }));

    expect(onSubmitStatus).toHaveBeenCalledWith({
      status: "SUBMITTED",
      note: undefined,
      confirmSubmit: true,
    });
  });
});
