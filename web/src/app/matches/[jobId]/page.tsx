"use client";

import { FormEvent, useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { ProtectedShell } from "@/components/ProtectedShell";
import { EmptyState, ErrorState, LoadingState } from "@/components/StateViews";
import { apiFetch, ApiError } from "@/lib/api";
import type { Job, Match, Resume } from "@/lib/types";
import { formatScore } from "@/lib/format";

export default function MatchAnalysisPage() {
  const params = useParams<{ jobId: string }>();
  const jobId = params.jobId;
  const [loading, setLoading] = useState(true);
  const [running, setRunning] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [runError, setRunError] = useState<string | null>(null);
  const [job, setJob] = useState<Job | null>(null);
  const [resumes, setResumes] = useState<Resume[]>([]);
  const [resumeId, setResumeId] = useState("");
  const [match, setMatch] = useState<Match | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [jobRes, resumeRes, matches] = await Promise.all([
        apiFetch<Job>(`/jobs/${jobId}`),
        apiFetch<Resume[]>("/resumes"),
        apiFetch<Match[]>("/matches"),
      ]);
      setJob(jobRes);
      setResumes(resumeRes);
      const primary = resumeRes.find((r) => r.primary) ?? resumeRes[0];
      if (primary) setResumeId(primary.id);
      const existing = matches.find((m) => m.jobId === jobId) ?? null;
      setMatch(existing);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Failed to load match analysis.");
    } finally {
      setLoading(false);
    }
  }, [jobId]);

  useEffect(() => {
    void load();
  }, [load]);

  async function onRunMatch(event: FormEvent) {
    event.preventDefault();
    setRunError(null);
    if (!resumeId) {
      setRunError("Select a resume to run matching.");
      return;
    }
    setRunning(true);
    try {
      const result = await apiFetch<Match>("/matches", {
        method: "POST",
        body: { jobId, resumeId },
      });
      setMatch(result);
    } catch (err) {
      setRunError(err instanceof ApiError ? err.message : "Matching failed.");
    } finally {
      setRunning(false);
    }
  }

  return (
    <ProtectedShell>
      <header className="mb-6">
        <p className="text-sm font-medium uppercase tracking-wide text-teal-800">Match analysis</p>
        <h1 className="font-display text-3xl text-slate-900">{job?.title || "Job match"}</h1>
        <p className="mt-1 text-slate-600">
          Review skill fit and gaps before preparing documents.{" "}
          <Link href={`/jobs/${jobId}`} className="text-teal-800 underline">
            Back to job
          </Link>
        </p>
      </header>

      {loading ? <LoadingState /> : null}
      {error ? <ErrorState message={error} onRetry={() => void load()} /> : null}

      {!loading && !error ? (
        <div className="space-y-6">
          <section className="panel">
            <h2 className="font-display text-xl text-slate-900">Run match</h2>
            <form className="mt-4 flex flex-wrap items-end gap-3" onSubmit={onRunMatch}>
              <div className="min-w-[220px] flex-1">
                <label htmlFor="match-resume" className="label">
                  Resume
                </label>
                <select
                  id="match-resume"
                  className="field"
                  value={resumeId}
                  onChange={(e) => setResumeId(e.target.value)}
                >
                  <option value="">Select resume</option>
                  {resumes.map((r) => (
                    <option key={r.id} value={r.id}>
                      {r.title}
                    </option>
                  ))}
                </select>
              </div>
              <button type="submit" className="btn-primary" disabled={running}>
                {running ? "Matching…" : "Analyze match"}
              </button>
            </form>
            {runError ? (
              <p role="alert" aria-live="assertive" className="mt-3 text-sm text-rose-700">
                {runError}
              </p>
            ) : null}
          </section>

          {!match ? (
            <EmptyState title="No match yet" message="Run analysis against a resume to see scores and gaps." />
          ) : (
            <section className="panel space-y-4" aria-labelledby="match-results">
              <h2 id="match-results" className="font-display text-xl text-slate-900">
                Results
              </h2>
              <dl className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
                {[
                  ["Overall", match.overallScore],
                  ["Skills", match.skillScore],
                  ["Experience", match.experienceMatch],
                  ["Semantic", match.semanticScore],
                ].map(([label, value]) => (
                  <div key={label as string} className="rounded-lg bg-teal-50/80 px-3 py-2">
                    <dt className="text-xs uppercase tracking-wide text-teal-900">{label}</dt>
                    <dd className="font-display text-2xl text-slate-900">{formatScore(value as number | null)}</dd>
                  </div>
                ))}
              </dl>
              <p className="text-sm text-slate-700">
                <span className="font-medium">Recommendation:</span> {match.recommendation || "—"}
              </p>
              <p className="text-sm text-slate-700">
                <span className="font-medium">Rationale:</span> {match.rationale || "—"}
              </p>
              <div className="grid gap-4 md:grid-cols-2">
                <div>
                  <h3 className="text-sm font-semibold text-slate-800">Matched skills</h3>
                  <p className="mt-1 text-sm text-slate-600">
                    {match.matchedSkills?.length ? match.matchedSkills.join(", ") : "None listed"}
                  </p>
                </div>
                <div>
                  <h3 className="text-sm font-semibold text-slate-800">Missing skills</h3>
                  <p className="mt-1 text-sm text-slate-600">
                    {match.missingSkills?.length ? match.missingSkills.join(", ") : "None listed"}
                  </p>
                </div>
              </div>
            </section>
          )}
        </div>
      ) : null}
    </ProtectedShell>
  );
}
