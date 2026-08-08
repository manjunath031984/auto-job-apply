"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { ProtectedShell } from "@/components/ProtectedShell";
import { EmptyState, ErrorState, LoadingState } from "@/components/StateViews";
import { apiFetch, ApiError } from "@/lib/api";
import type { Application, ApplicationStatus, Job } from "@/lib/types";
import { APPLICATION_STATUSES } from "@/lib/types";
import { formatDate, statusLabel } from "@/lib/format";

export default function ApplicationsPage() {
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [apps, setApps] = useState<Application[]>([]);
  const [jobsById, setJobsById] = useState<Record<string, Job>>({});
  const [statusFilter, setStatusFilter] = useState<ApplicationStatus | "ALL">("ALL");

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const list = await apiFetch<Application[]>("/applications");
      setApps(list);
      const uniqueJobIds = Array.from(new Set(list.map((a) => a.jobId)));
      const entries = await Promise.all(
        uniqueJobIds.map(async (jobId) => {
          try {
            const job = await apiFetch<Job>(`/jobs/${jobId}`);
            return [jobId, job] as const;
          } catch {
            return null;
          }
        }),
      );
      const map: Record<string, Job> = {};
      for (const entry of entries) {
        if (entry) map[entry[0]] = entry[1];
      }
      setJobsById(map);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Failed to load applications.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const filtered = useMemo(
    () => (statusFilter === "ALL" ? apps : apps.filter((a) => a.status === statusFilter)),
    [apps, statusFilter],
  );

  return (
    <ProtectedShell>
      <header className="mb-6 flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-3xl text-slate-900">Application tracker</h1>
          <p className="mt-1 text-slate-600">Follow each application through review, submit, and outcomes.</p>
        </div>
        <div>
          <label htmlFor="status-filter" className="label">
            Filter by status
          </label>
          <select
            id="status-filter"
            className="field"
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value as ApplicationStatus | "ALL")}
          >
            <option value="ALL">All</option>
            {APPLICATION_STATUSES.map((status) => (
              <option key={status} value={status}>
                {statusLabel(status)}
              </option>
            ))}
          </select>
        </div>
      </header>

      {loading ? <LoadingState /> : null}
      {error ? <ErrorState message={error} onRetry={() => void load()} /> : null}

      {!loading && !error ? (
        filtered.length === 0 ? (
          <EmptyState
            title="No applications"
            message="Create a draft from a job page, then review before submitting."
            action={
              <Link href="/jobs" className="btn-primary">
                Browse jobs
              </Link>
            }
          />
        ) : (
          <div className="overflow-x-auto rounded-xl border border-slate-200/80 bg-white/75 shadow-sm">
            <table className="min-w-full text-left text-sm">
              <caption className="sr-only">Applications</caption>
              <thead className="border-b border-slate-200 bg-slate-50/80 text-slate-600">
                <tr>
                  <th scope="col" className="px-4 py-3 font-medium">
                    Job
                  </th>
                  <th scope="col" className="px-4 py-3 font-medium">
                    Status
                  </th>
                  <th scope="col" className="px-4 py-3 font-medium">
                    Submitted
                  </th>
                  <th scope="col" className="px-4 py-3 font-medium">
                    Actions
                  </th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((app) => (
                  <tr key={app.id} className="border-b border-slate-100 last:border-0">
                    <td className="px-4 py-3 text-slate-800">
                      {jobsById[app.jobId]?.title || app.jobId.slice(0, 8)}
                    </td>
                    <td className="px-4 py-3">
                      <span className="rounded-full bg-teal-50 px-2.5 py-1 text-xs font-medium text-teal-900">
                        {statusLabel(app.status)}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-slate-600">{formatDate(app.submittedAt)}</td>
                    <td className="px-4 py-3">
                      <Link href={`/applications/${app.id}/review`} className="text-teal-800 underline">
                        Review
                      </Link>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )
      ) : null}
    </ProtectedShell>
  );
}
