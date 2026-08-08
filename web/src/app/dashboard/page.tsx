"use client";

import { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { ProtectedShell } from "@/components/ProtectedShell";
import { EmptyState, ErrorState, LoadingState } from "@/components/StateViews";
import { apiFetch, ApiError } from "@/lib/api";
import type { Application, JobPage, MeResponse, Resume } from "@/lib/types";
import { statusLabel } from "@/lib/format";

export default function DashboardPage() {
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [me, setMe] = useState<MeResponse | null>(null);
  const [apps, setApps] = useState<Application[]>([]);
  const [resumes, setResumes] = useState<Resume[]>([]);
  const [jobCount, setJobCount] = useState(0);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [meRes, appsRes, resumesRes, jobsRes] = await Promise.all([
        apiFetch<MeResponse>("/auth/me"),
        apiFetch<Application[]>("/applications"),
        apiFetch<Resume[]>("/resumes"),
        apiFetch<JobPage>("/jobs?page=0&size=1"),
      ]);
      setMe(meRes);
      setApps(appsRes);
      setResumes(resumesRes);
      setJobCount(jobsRes.totalElements);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Failed to load dashboard.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const submitted = apps.filter((a) => a.status === "SUBMITTED").length;
  const review = apps.filter((a) => a.status === "USER_REVIEW").length;

  return (
    <ProtectedShell>
      <header className="mb-6">
        <h1 className="font-display text-3xl text-slate-900">Dashboard</h1>
        <p className="mt-1 text-slate-600">
          {me ? `Signed in as ${me.email}` : "Overview of your job search pipeline."}
        </p>
      </header>

      {loading ? <LoadingState /> : null}
      {error ? <ErrorState message={error} onRetry={() => void load()} /> : null}

      {!loading && !error ? (
        <div className="space-y-6">
          <section aria-labelledby="stats-heading" className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <h2 id="stats-heading" className="sr-only">
              Pipeline stats
            </h2>
            {[
              { label: "Applications", value: apps.length },
              { label: "Awaiting review", value: review },
              { label: "Submitted", value: submitted },
              { label: "Jobs", value: jobCount },
            ].map((stat) => (
              <div key={stat.label} className="panel">
                <p className="text-sm text-slate-600">{stat.label}</p>
                <p className="mt-1 font-display text-3xl text-teal-800">{stat.value}</p>
              </div>
            ))}
          </section>

          <section aria-labelledby="quick-links" className="panel">
            <h2 id="quick-links" className="font-display text-xl text-slate-900">
              Quick actions
            </h2>
            <ul className="mt-3 flex flex-wrap gap-3">
              <li>
                <Link href="/jobs" className="btn-primary">
                  Discover jobs
                </Link>
              </li>
              <li>
                <Link href="/resume" className="btn-secondary">
                  Manage resumes ({resumes.length})
                </Link>
              </li>
              <li>
                <Link href="/applications" className="btn-secondary">
                  Track applications
                </Link>
              </li>
            </ul>
          </section>

          <section aria-labelledby="recent-apps" className="panel">
            <h2 id="recent-apps" className="font-display text-xl text-slate-900">
              Recent applications
            </h2>
            {apps.length === 0 ? (
              <div className="mt-4">
                <EmptyState
                  title="No applications yet"
                  message="Create an application from a job detail page."
                  action={
                    <Link href="/jobs" className="btn-primary">
                      Browse jobs
                    </Link>
                  }
                />
              </div>
            ) : (
              <ul className="mt-4 divide-y divide-slate-200">
                {apps.slice(0, 5).map((app) => (
                  <li key={app.id} className="flex flex-wrap items-center justify-between gap-2 py-3">
                    <div>
                      <p className="font-medium text-slate-800">Application {app.id.slice(0, 8)}</p>
                      <p className="text-sm text-slate-600">{statusLabel(app.status)}</p>
                    </div>
                    <Link href={`/applications/${app.id}/review`} className="btn-secondary">
                      Review
                    </Link>
                  </li>
                ))}
              </ul>
            )}
          </section>
        </div>
      ) : null}
    </ProtectedShell>
  );
}
