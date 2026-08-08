"use client";

import { FormEvent, useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { ProtectedShell } from "@/components/ProtectedShell";
import { EmptyState, ErrorState, LoadingState } from "@/components/StateViews";
import { apiFetch, ApiError } from "@/lib/api";
import type { DiscoveryRun, Job, JobPage, Resume, StartDiscoveryRequest } from "@/lib/types";

export default function JobsPage() {
  const [loading, setLoading] = useState(true);
  const [discovering, setDiscovering] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [discoverError, setDiscoverError] = useState<string | null>(null);
  const [jobs, setJobs] = useState<Job[]>([]);
  const [total, setTotal] = useState(0);
  const [query, setQuery] = useState("");
  const [titleFilter, setTitleFilter] = useState("");
  const [resumes, setResumes] = useState<Resume[]>([]);
  const [resumeId, setResumeId] = useState("");
  const [lastRun, setLastRun] = useState<DiscoveryRun | null>(null);

  const loadJobs = useCallback(async (title?: string) => {
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams({ page: "0", size: "20", sortBy: "createdAt", sortDir: "desc" });
      if (title?.trim()) params.set("title", title.trim());
      const page = await apiFetch<JobPage>(`/jobs?${params.toString()}`);
      setJobs(page.content);
      setTotal(page.totalElements);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Failed to load jobs.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void (async () => {
      try {
        const list = await apiFetch<Resume[]>("/resumes");
        setResumes(list);
        const primary = list.find((r) => r.primary) ?? list[0];
        if (primary) setResumeId(primary.id);
      } catch {
        // resumes optional for listing
      }
      await loadJobs();
    })();
  }, [loadJobs]);

  async function onFilter(event: FormEvent) {
    event.preventDefault();
    await loadJobs(titleFilter);
  }

  async function onDiscover(event: FormEvent) {
    event.preventDefault();
    setDiscoverError(null);
    setDiscovering(true);
    try {
      const body: StartDiscoveryRequest = {
        query: query.trim() || undefined,
        resumeId: resumeId || undefined,
        limit: 20,
      };
      const run = await apiFetch<DiscoveryRun>("/discovery/runs", { method: "POST", body });
      setLastRun(run);
      await loadJobs(titleFilter);
    } catch (err) {
      setDiscoverError(err instanceof ApiError ? err.message : "Discovery failed.");
    } finally {
      setDiscovering(false);
    }
  }

  return (
    <ProtectedShell>
      <header className="mb-6">
        <h1 className="font-display text-3xl text-slate-900">Jobs</h1>
        <p className="mt-1 text-slate-600">Discover permitted roles and browse jobs you own.</p>
      </header>

      <section aria-labelledby="discover-heading" className="panel mb-6">
        <h2 id="discover-heading" className="font-display text-xl text-slate-900">
          Run discovery
        </h2>
        <form className="mt-4 grid gap-4 md:grid-cols-2" onSubmit={onDiscover}>
          <div className="md:col-span-2">
            <label htmlFor="discover-query" className="label">
              Search query
            </label>
            <input
              id="discover-query"
              className="field"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="e.g. senior java backend"
            />
          </div>
          <div>
            <label htmlFor="discover-resume" className="label">
              Resume for ranking
            </label>
            <select
              id="discover-resume"
              className="field"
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
          <div className="flex items-end">
            <button type="submit" className="btn-primary" disabled={discovering}>
              {discovering ? "Running…" : "Start discovery"}
            </button>
          </div>
        </form>
        {discoverError ? (
          <p role="alert" aria-live="assertive" className="mt-3 text-sm text-rose-700">
            {discoverError}
          </p>
        ) : null}
        {lastRun ? (
          <p role="status" aria-live="polite" className="mt-3 text-sm text-teal-800">
            Discovery {lastRun.status}: found {lastRun.discoveredCount}, matched {lastRun.matchedCount}.
            {lastRun.reviewRequiredMessage ? ` ${lastRun.reviewRequiredMessage}` : ""}
          </p>
        ) : null}
      </section>

      <form className="mb-4 flex flex-wrap gap-3" onSubmit={onFilter}>
        <div className="min-w-[200px] flex-1">
          <label htmlFor="title-filter" className="label">
            Filter by title
          </label>
          <input
            id="title-filter"
            className="field"
            value={titleFilter}
            onChange={(e) => setTitleFilter(e.target.value)}
          />
        </div>
        <div className="flex items-end">
          <button type="submit" className="btn-secondary">
            Apply filter
          </button>
        </div>
      </form>

      {loading ? <LoadingState /> : null}
      {error ? <ErrorState message={error} onRetry={() => void loadJobs(titleFilter)} /> : null}

      {!loading && !error ? (
        jobs.length === 0 ? (
          <EmptyState
            title="No jobs yet"
            message="Run discovery or create jobs via the API to get started."
          />
        ) : (
          <section aria-labelledby="jobs-list-heading">
            <h2 id="jobs-list-heading" className="mb-3 text-sm font-medium text-slate-600">
              {total} job{total === 1 ? "" : "s"}
            </h2>
            <ul className="space-y-3">
              {jobs.map((job) => (
                <li key={job.id} className="panel">
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div>
                      <h3 className="font-display text-xl text-slate-900">{job.title}</h3>
                      <p className="text-sm text-slate-600">
                        {[job.company, job.location, job.employmentType].filter(Boolean).join(" · ")}
                      </p>
                    </div>
                    <div className="flex flex-wrap gap-2">
                      <Link href={`/jobs/${job.id}`} className="btn-secondary">
                        Details
                      </Link>
                      <Link href={`/matches/${job.id}`} className="btn-primary">
                        Match analysis
                      </Link>
                    </div>
                  </div>
                </li>
              ))}
            </ul>
          </section>
        )
      ) : null}
    </ProtectedShell>
  );
}
