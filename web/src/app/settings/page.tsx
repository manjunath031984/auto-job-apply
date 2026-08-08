"use client";

import { FormEvent, useCallback, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { ProtectedShell } from "@/components/ProtectedShell";
import { ErrorState, LoadingState } from "@/components/StateViews";
import { apiFetch, ApiError } from "@/lib/api";
import { clearToken, getEmailLabel } from "@/lib/auth";
import type { Profile } from "@/lib/types";

type Prefs = {
  emailDigest: boolean;
  interviewReminders: boolean;
};

export default function SettingsPage() {
  const router = useRouter();
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [prefs, setPrefs] = useState<Prefs>({ emailDigest: true, interviewReminders: true });
  const email = getEmailLabel();

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const profile = await apiFetch<Profile>("/profiles/me");
      const stored = (profile.preferences || {}) as Partial<Prefs>;
      setPrefs({
        emailDigest: stored.emailDigest ?? true,
        interviewReminders: stored.interviewReminders ?? true,
      });
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Failed to load settings.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  async function onSave(event: FormEvent) {
    event.preventDefault();
    setMessage(null);
    setSaving(true);
    try {
      await apiFetch<Profile>("/profiles/me", {
        method: "PUT",
        body: { preferences: prefs },
      });
      setMessage("Settings saved.");
    } catch (err) {
      setMessage(err instanceof ApiError ? err.message : "Failed to save settings.");
    } finally {
      setSaving(false);
    }
  }

  function onLogout() {
    clearToken();
    router.replace("/login");
  }

  return (
    <ProtectedShell>
      <header className="mb-6">
        <h1 className="font-display text-3xl text-slate-900">Settings</h1>
        <p className="mt-1 text-slate-600">Preferences and session controls for your account.</p>
      </header>

      {loading ? <LoadingState /> : null}
      {error ? <ErrorState message={error} onRetry={() => void load()} /> : null}

      {!loading && !error ? (
        <div className="space-y-6 max-w-xl">
          <section className="panel">
            <h2 className="font-display text-xl text-slate-900">Session</h2>
            <p className="mt-2 text-sm text-slate-600">
              Signed in{email ? ` as ${email}` : ""}. Tokens are stored in a cookie and localStorage backup
              only — no JWT secrets are embedded in this app.
            </p>
            <button type="button" className="btn-secondary mt-4" onClick={onLogout}>
              Log out
            </button>
          </section>

          <form className="panel space-y-4" onSubmit={onSave}>
            <h2 className="font-display text-xl text-slate-900">Notifications</h2>
            {(
              [
                ["emailDigest", "Weekly email digest"],
                ["interviewReminders", "Interview reminders"],
              ] as const
            ).map(([key, label]) => (
              <div key={key} className="flex items-center gap-2">
                <input
                  id={key}
                  type="checkbox"
                  checked={prefs[key]}
                  onChange={(e) => setPrefs((prev) => ({ ...prev, [key]: e.target.checked }))}
                  className="h-4 w-4 rounded border-slate-300 text-teal-700 focus:ring-teal-600"
                />
                <label htmlFor={key} className="text-sm text-slate-700">
                  {label}
                </label>
              </div>
            ))}
            {message ? (
              <p role="status" aria-live="polite" className="text-sm text-teal-800">
                {message}
              </p>
            ) : null}
            <button type="submit" className="btn-primary" disabled={saving}>
              {saving ? "Saving…" : "Save preferences"}
            </button>
          </form>
        </div>
      ) : null}
    </ProtectedShell>
  );
}
