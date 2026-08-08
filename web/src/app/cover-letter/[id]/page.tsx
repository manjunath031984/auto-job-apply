"use client";

import { useCallback, useEffect, useState } from "react";
import { useParams } from "next/navigation";
import { ProtectedShell } from "@/components/ProtectedShell";
import { ErrorState, LoadingState } from "@/components/StateViews";
import { apiFetch, ApiError } from "@/lib/api";
import type { CoverLetter } from "@/lib/types";

export default function CoverLetterPage() {
  const params = useParams<{ id: string }>();
  const id = params.id;
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [doc, setDoc] = useState<CoverLetter | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setDoc(await apiFetch<CoverLetter>(`/cover-letters/${id}`));
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Failed to load cover letter.");
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <ProtectedShell>
      <header className="mb-6">
        <h1 className="font-display text-3xl text-slate-900">Cover letter</h1>
        <p className="mt-1 text-slate-600">Generated cover letter for review before submit.</p>
      </header>
      {loading ? <LoadingState /> : null}
      {error ? <ErrorState message={error} onRetry={() => void load()} /> : null}
      {!loading && !error && doc ? (
        <article className="panel">
          <h2 className="font-display text-2xl text-slate-900">{doc.title}</h2>
          <pre className="mt-4 whitespace-pre-wrap font-sans text-sm leading-relaxed text-slate-800">
            {doc.content}
          </pre>
        </article>
      ) : null}
    </ProtectedShell>
  );
}
