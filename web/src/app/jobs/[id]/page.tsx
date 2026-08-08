"use client";

import { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { ProtectedShell } from "@/components/ProtectedShell";
import { ErrorState, LoadingState } from "@/components/StateViews";
import { apiFetch, ApiError } from "@/lib/api";
import type { Application, Job, Resume } from "@/lib/types";
import { formatDate } from "@/lib/format";

export default function JobDetailsPage() {
  const params = useParams<{ id: string }>();
  const jobId = params.id;
  const [loading, setLoading] = useState(true);
  const [creating, setCreating] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [job, setJob] = useState<Job | null>(null);
  const [resumes, setResumes] = useState<Resume[]>([]);
  const [resumeId, setResumeId] = useState("");
  const [createdAppId, setCreatedAppId] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [jobRes, resumeRes] = await Promise.all([
        apiFetch<Job>(`/jobs/${jobId}`),
        apiFetch<Resume[]>("/resumes"),
      ]);
      setJob(jobRes);
      setResumes(resumeRes);
      const primary = resumeRes.find((r) => r.primary) ?? resumeRes[0];
      if (primary) setResumeId(primary.id);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Failed to load job.");
    } finally {
      setLoading(false);
    }
  }, [jobId]);

  useEffect(() => {
    void load();
  }, [load]);

  async function createApplication() {
    setActionError(null);
    setCreating(true);
    try {
      const app = await apiFetch<Application>("/applications", {
        method: "POST",
        body: {
          jobId,
          resumeId: resumeId || undefined,
        },
      });
      setCreatedAppId(app.id);
    } catch (err) {
      setActionError(err instanceof ApiError ? err.message : "Could not create application.");
    } finally {
      setCreating(false);
    }
  }

  return (
    <ProtectedShell>
      {loading ? <LoadingState /> : null}
      {error ? <ErrorState message={error} onRetry={() => void load()} /> : null}
      {!loading && !error && job ? (
        <article className="space-y-6">
          <header>
            <p className="text-sm font-medium uppercase tracking-wide text-teal-800">Job details</p>
            <h1 className="font-display text-3xl text-slate-900">{job.title}</h1>
            <p className="mt-1 text-slate-600">
              {[job.company, job.location, job.employmentType].filter(Boolean).join(" · ")}
            </p>
          </header>

          <section className="panel space-y-2 text-sm text-slate-700">
            <p>
              <span className="font-medium">Posted:</span> {formatDate(job.postedDate)}
            </p>
            <p>
              <span className="font-medium">Source:</span> {job.source || "—"}
            </p>
            {job.sourceUrl ? (
              <p>
                <span className="font-medium">URL:</span>{" "}
                <a href={job.sourceUrl} className="text-teal-800 underline" target="_blank" rel="noreferrer">
                  {job.sourceUrl}
                </a>
              </p>
            ) : null}
            {job.skills?.length ? (
              <p>
                <span className="font-medium">Skills:</span> {job.skills.join(", ")}
              </p>
            ) : null}
          </section>

          <section className="panel">
            <h2 className="font-display text-xl text-slate-900">Description</h2>
            <p className="mt-3 whitespace-pre-wrap text-sm leading-relaxed text-slate-700">
              {job.description || "No description provided."}
            </p>
          </section>

          <section className="panel space-y-4">
            <h2 className="font-display text-xl text-slate-900">Next steps</h2>
            <div className="flex flex-wrap gap-3">
              <Link href={`/matches/${job.id}`} className="btn-secondary">
                Match analysis
              </Link>
            </div>
            <div>
              <label htmlFor="app-resume" className="label">
                Resume for draft application
              </label>
              <select
                id="app-resume"
                className="field max-w-md"
                value={resumeId}
                onChange={(e) => setResumeId(e.target.value)}
              >
                <option value="">None</option>
                {resumes.map((r) => (
                  <option key={r.id} value={r.id}>
                    {r.title}
                  </option>
                ))}
              </select>
            </div>
            <button type="button" className="btn-primary" onClick={() => void createApplication()} disabled={creating}>
              {creating ? "Creating…" : "Create draft application"}
            </button>
            {actionError ? (
              <p role="alert" aria-live="assertive" className="text-sm text-rose-700">
                {actionError}
              </p>
            ) : null}
            {createdAppId ? (
              <p role="status" aria-live="polite" className="text-sm text-teal-800">
                Draft created.{" "}
                <Link href={`/applications/${createdAppId}/review`} className="underline">
                  Open application review
                </Link>
              </p>
            ) : null}
          </section>
        </article>
      ) : null}
    </ProtectedShell>
  );
}
