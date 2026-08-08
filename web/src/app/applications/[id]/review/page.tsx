"use client";

import { useCallback, useEffect, useState } from "react";
import { useParams } from "next/navigation";
import { ProtectedShell } from "@/components/ProtectedShell";
import { ApplicationReviewForm, type SubmitStatusPayload } from "@/components/ApplicationReviewForm";
import { ErrorState, LoadingState } from "@/components/StateViews";
import { apiFetch, ApiError } from "@/lib/api";
import type { Application, CoverLetter, GeneratedResume, Job } from "@/lib/types";

export default function ApplicationReviewPage() {
  const params = useParams<{ id: string }>();
  const id = params.id;
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [application, setApplication] = useState<Application | null>(null);
  const [job, setJob] = useState<Job | null>(null);
  const [generatedResume, setGeneratedResume] = useState<GeneratedResume | null>(null);
  const [coverLetter, setCoverLetter] = useState<CoverLetter | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const app = await apiFetch<Application>(`/applications/${id}`);
      setApplication(app);
      try {
        setJob(await apiFetch<Job>(`/jobs/${app.jobId}`));
      } catch {
        setJob(null);
      }
      if (app.generatedResumeId) {
        try {
          setGeneratedResume(await apiFetch<GeneratedResume>(`/generated-resumes/${app.generatedResumeId}`));
        } catch {
          setGeneratedResume(null);
        }
      }
      if (app.coverLetterId) {
        try {
          setCoverLetter(await apiFetch<CoverLetter>(`/cover-letters/${app.coverLetterId}`));
        } catch {
          setCoverLetter(null);
        }
      }
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Failed to load application.");
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    void load();
  }, [load]);

  async function onSubmitStatus(payload: SubmitStatusPayload) {
    setBusy(true);
    try {
      const updated = await apiFetch<Application>(`/applications/${id}/status`, {
        method: "PUT",
        body: payload,
      });
      setApplication(updated);
    } finally {
      setBusy(false);
    }
  }

  return (
    <ProtectedShell>
      <header className="mb-6">
        <h1 className="font-display text-3xl text-slate-900">Application review</h1>
        <p className="mt-1 text-slate-600">
          Review documents and confirm before any submission. Auto-submit is disabled.
        </p>
      </header>
      {loading ? <LoadingState /> : null}
      {error ? <ErrorState message={error} onRetry={() => void load()} /> : null}
      {!loading && !error && application ? (
        <ApplicationReviewForm
          application={application}
          job={job}
          generatedResume={generatedResume}
          coverLetter={coverLetter}
          onSubmitStatus={onSubmitStatus}
          busy={busy}
        />
      ) : null}
    </ProtectedShell>
  );
}
