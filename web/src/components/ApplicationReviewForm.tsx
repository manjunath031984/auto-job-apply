"use client";

import { FormEvent, useState } from "react";
import type { Application, ApplicationStatus, CoverLetter, GeneratedResume, Job } from "@/lib/types";
import { APPLICATION_STATUSES } from "@/lib/types";
import { statusLabel } from "@/lib/format";
import Link from "next/link";

export type SubmitStatusPayload = {
  status: ApplicationStatus;
  note?: string;
  confirmSubmit?: boolean;
};

type Props = {
  application: Application;
  job?: Job | null;
  generatedResume?: GeneratedResume | null;
  coverLetter?: CoverLetter | null;
  onSubmitStatus: (payload: SubmitStatusPayload) => Promise<void>;
  busy?: boolean;
};

export function ApplicationReviewForm({
  application,
  job,
  generatedResume,
  coverLetter,
  onSubmitStatus,
  busy = false,
}: Props) {
  const [status, setStatus] = useState<ApplicationStatus>(application.status);
  const [note, setNote] = useState("");
  const [confirmSubmit, setConfirmSubmit] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setSuccess(null);

    if (status === "SUBMITTED" && application.status !== "SUBMITTED" && !confirmSubmit) {
      setError("Confirm submission before marking this application as SUBMITTED.");
      return;
    }

    try {
      await onSubmitStatus({
        status,
        note: note.trim() || undefined,
        confirmSubmit: status === "SUBMITTED" ? true : undefined,
      });
      setSuccess(`Status updated to ${statusLabel(status)}.`);
      setConfirmSubmit(false);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to update status.");
    }
  }

  return (
    <div className="space-y-6">
      <section className="panel">
        <h2 className="font-display text-xl text-slate-900">Application summary</h2>
        <dl className="mt-3 grid gap-2 text-sm text-slate-700 sm:grid-cols-2">
          <div>
            <dt className="font-medium">Application</dt>
            <dd className="font-mono text-xs">{application.id}</dd>
          </div>
          <div>
            <dt className="font-medium">Current status</dt>
            <dd>{statusLabel(application.status)}</dd>
          </div>
          <div>
            <dt className="font-medium">Job</dt>
            <dd>
              {job ? (
                <Link href={`/jobs/${job.id}`} className="text-teal-800 underline">
                  {job.title}
                </Link>
              ) : (
                application.jobId
              )}
            </dd>
          </div>
          <div>
            <dt className="font-medium">Notes</dt>
            <dd>{application.notes || "—"}</dd>
          </div>
        </dl>
        {(generatedResume || application.generatedResumeId) && (
          <p className="mt-3 text-sm">
            <Link
              href={`/customized-resume/${generatedResume?.id || application.generatedResumeId}`}
              className="text-teal-800 underline"
            >
              View customized resume
            </Link>
          </p>
        )}
        {(coverLetter || application.coverLetterId) && (
          <p className="mt-2 text-sm">
            <Link
              href={`/cover-letter/${coverLetter?.id || application.coverLetterId}`}
              className="text-teal-800 underline"
            >
              View cover letter
            </Link>
          </p>
        )}
      </section>

      <form className="panel space-y-4" onSubmit={handleSubmit} noValidate>
        <h2 className="font-display text-xl text-slate-900">Update status</h2>
        <div>
          <label htmlFor="application-status" className="label">
            Status
          </label>
          <select
            id="application-status"
            className="field max-w-md"
            value={status}
            onChange={(e) => {
              setStatus(e.target.value as ApplicationStatus);
              setConfirmSubmit(false);
            }}
          >
            {APPLICATION_STATUSES.map((value) => (
              <option key={value} value={value}>
                {statusLabel(value)}
              </option>
            ))}
          </select>
        </div>
        <div>
          <label htmlFor="status-note" className="label">
            Note (optional)
          </label>
          <textarea
            id="status-note"
            className="field"
            rows={3}
            value={note}
            onChange={(e) => setNote(e.target.value)}
          />
        </div>

        {status === "SUBMITTED" && application.status !== "SUBMITTED" ? (
          <div className="rounded-lg border border-amber-300 bg-amber-50 px-4 py-3">
            <div className="flex items-start gap-2">
              <input
                id="confirm-submit"
                type="checkbox"
                checked={confirmSubmit}
                onChange={(e) => setConfirmSubmit(e.target.checked)}
                className="mt-1 h-4 w-4 rounded border-slate-300 text-teal-700 focus:ring-teal-600"
              />
              <label htmlFor="confirm-submit" className="text-sm text-amber-950">
                I confirm I want to submit this application. Submissions are never automatic and require
                this explicit confirmation (`confirmSubmit=true`).
              </label>
            </div>
          </div>
        ) : null}

        {error ? (
          <p role="alert" aria-live="assertive" className="text-sm text-rose-700">
            {error}
          </p>
        ) : null}
        {success ? (
          <p role="status" aria-live="polite" className="text-sm text-teal-800">
            {success}
          </p>
        ) : null}

        <button type="submit" className="btn-primary" disabled={busy}>
          {busy ? "Updating…" : "Update status"}
        </button>
      </form>
    </div>
  );
}
