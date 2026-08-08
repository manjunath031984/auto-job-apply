"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import { ProtectedShell } from "@/components/ProtectedShell";
import { EmptyState, ErrorState, LoadingState } from "@/components/StateViews";
import { apiFetch, ApiError } from "@/lib/api";
import type { Application, ApplicationStatus, Match } from "@/lib/types";
import { APPLICATION_STATUSES } from "@/lib/types";
import { formatScore, statusLabel } from "@/lib/format";

export default function AnalyticsPage() {
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [apps, setApps] = useState<Application[]>([]);
  const [matches, setMatches] = useState<Match[]>([]);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [appsRes, matchesRes] = await Promise.all([
        apiFetch<Application[]>("/applications"),
        apiFetch<Match[]>("/matches"),
      ]);
      setApps(appsRes);
      setMatches(matchesRes);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Failed to load analytics.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const byStatus = useMemo(() => {
    const counts = Object.fromEntries(APPLICATION_STATUSES.map((s) => [s, 0])) as Record<
      ApplicationStatus,
      number
    >;
    for (const app of apps) {
      counts[app.status] = (counts[app.status] || 0) + 1;
    }
    return counts;
  }, [apps]);

  const avgMatch = useMemo(() => {
    const scores = matches
      .map((m) => (m.overallScore == null ? null : Number(m.overallScore)))
      .filter((n): n is number => n !== null && !Number.isNaN(n));
    if (!scores.length) return null;
    return scores.reduce((a, b) => a + b, 0) / scores.length;
  }, [matches]);

  return (
    <ProtectedShell>
      <header className="mb-6">
        <h1 className="font-display text-3xl text-slate-900">Analytics</h1>
        <p className="mt-1 text-slate-600">Pipeline counts and match quality derived from your data.</p>
      </header>

      {loading ? <LoadingState /> : null}
      {error ? <ErrorState message={error} onRetry={() => void load()} /> : null}

      {!loading && !error ? (
        apps.length === 0 && matches.length === 0 ? (
          <EmptyState title="No analytics yet" message="Applications and matches will appear here once created." />
        ) : (
          <div className="space-y-6">
            <section className="grid gap-4 sm:grid-cols-3">
              <div className="panel">
                <p className="text-sm text-slate-600">Total applications</p>
                <p className="font-display text-3xl text-teal-800">{apps.length}</p>
              </div>
              <div className="panel">
                <p className="text-sm text-slate-600">Matches analyzed</p>
                <p className="font-display text-3xl text-teal-800">{matches.length}</p>
              </div>
              <div className="panel">
                <p className="text-sm text-slate-600">Avg overall match</p>
                <p className="font-display text-3xl text-teal-800">{formatScore(avgMatch)}</p>
              </div>
            </section>

            <section className="panel" aria-labelledby="status-breakdown">
              <h2 id="status-breakdown" className="font-display text-xl text-slate-900">
                Status breakdown
              </h2>
              <ul className="mt-4 space-y-2">
                {APPLICATION_STATUSES.map((status) => {
                  const count = byStatus[status];
                  const pct = apps.length ? Math.round((count / apps.length) * 100) : 0;
                  return (
                    <li key={status}>
                      <div className="mb-1 flex justify-between text-sm text-slate-700">
                        <span>{statusLabel(status)}</span>
                        <span>
                          {count} ({pct}%)
                        </span>
                      </div>
                      <div className="h-2 rounded-full bg-slate-200">
                        <div
                          className="h-2 rounded-full bg-teal-600"
                          style={{ width: `${pct}%` }}
                          aria-hidden
                        />
                      </div>
                    </li>
                  );
                })}
              </ul>
            </section>
          </div>
        )
      ) : null}
    </ProtectedShell>
  );
}
