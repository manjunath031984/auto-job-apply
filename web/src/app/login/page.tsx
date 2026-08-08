"use client";

import { Suspense, useMemo, useState, type FormEvent } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { setToken } from "@/lib/auth";
import { apiFetch } from "@/lib/api";
import type { MeResponse } from "@/lib/types";
import { LoadingState } from "@/components/StateViews";

function LoginForm() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const nextPath = useMemo(() => {
    const next = searchParams.get("next");
    return next && next.startsWith("/") ? next : "/dashboard";
  }, [searchParams]);

  const [token, setTokenValue] = useState("");
  const [email, setEmail] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);
    const trimmed = token.trim();
    if (!trimmed) {
      setError("Access token is required.");
      return;
    }

    setSubmitting(true);
    try {
      setToken(trimmed, email.trim() || undefined);
      await apiFetch<MeResponse>("/auth/me", { redirectOn401: false });
      router.replace(nextPath);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to sign in with that token.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="mx-auto flex min-h-screen max-w-lg flex-col justify-center px-4 py-10">
      <div className="panel">
        <p className="font-display text-3xl text-slate-900">Auto Job Apply</p>
        <h1 className="mt-2 text-xl font-semibold text-slate-800">Sign in</h1>
        <p className="mt-1 text-sm text-slate-600">
          Paste your Supabase access token. Ownership is derived from the JWT — never send a user id.
        </p>

        <form className="mt-6 space-y-4" onSubmit={onSubmit} noValidate>
          <div>
            <label htmlFor="access-token" className="label">
              Access token <span className="text-rose-600">*</span>
            </label>
            <textarea
              id="access-token"
              name="token"
              required
              rows={5}
              value={token}
              onChange={(e) => setTokenValue(e.target.value)}
              className="field font-mono text-xs"
              autoComplete="off"
              aria-required="true"
              aria-invalid={error ? true : undefined}
              aria-describedby={error ? "login-error" : undefined}
            />
          </div>
          <div>
            <label htmlFor="email-label" className="label">
              Email label (optional)
            </label>
            <input
              id="email-label"
              name="email"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="field"
              autoComplete="email"
            />
          </div>

          {error ? (
            <p id="login-error" role="alert" aria-live="assertive" className="text-sm text-rose-700">
              {error}
            </p>
          ) : null}

          <button type="submit" className="btn-primary w-full" disabled={submitting}>
            {submitting ? "Signing in…" : "Continue"}
          </button>
        </form>
      </div>
    </div>
  );
}

export default function LoginPage() {
  return (
    <Suspense fallback={<LoadingState title="Loading login" />}>
      <LoginForm />
    </Suspense>
  );
}
