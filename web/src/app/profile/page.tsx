"use client";

import { FormEvent, useCallback, useEffect, useState } from "react";
import { ProtectedShell } from "@/components/ProtectedShell";
import { ErrorState, LoadingState } from "@/components/StateViews";
import { apiFetch, ApiError } from "@/lib/api";
import type { Profile, UpdateProfileRequest } from "@/lib/types";

const EMPTY: UpdateProfileRequest = {
  fullName: "",
  phone: "",
  location: "",
  headline: "",
  summary: "",
  linkedinUrl: "",
  githubUrl: "",
  portfolioUrl: "",
};

export default function ProfilePage() {
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [form, setForm] = useState<UpdateProfileRequest>(EMPTY);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const profile = await apiFetch<Profile>("/profiles/me");
      setForm({
        fullName: profile.fullName ?? "",
        phone: profile.phone ?? "",
        location: profile.location ?? "",
        headline: profile.headline ?? "",
        summary: profile.summary ?? "",
        linkedinUrl: profile.linkedinUrl ?? "",
        githubUrl: profile.githubUrl ?? "",
        portfolioUrl: profile.portfolioUrl ?? "",
      });
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Failed to load profile.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  function updateField<K extends keyof UpdateProfileRequest>(key: K, value: UpdateProfileRequest[K]) {
    setForm((prev) => ({ ...prev, [key]: value }));
  }

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    setFormError(null);
    setSuccess(null);

    if (!form.fullName?.trim()) {
      setFormError("Full name is required.");
      return;
    }
    if ((form.fullName?.length ?? 0) > 200) {
      setFormError("Full name must be 200 characters or fewer.");
      return;
    }

    setSaving(true);
    try {
      const updated = await apiFetch<Profile>("/profiles/me", {
        method: "PUT",
        body: {
          ...form,
          fullName: form.fullName?.trim(),
          phone: form.phone?.trim() || undefined,
          location: form.location?.trim() || undefined,
          headline: form.headline?.trim() || undefined,
          summary: form.summary?.trim() || undefined,
          linkedinUrl: form.linkedinUrl?.trim() || undefined,
          githubUrl: form.githubUrl?.trim() || undefined,
          portfolioUrl: form.portfolioUrl?.trim() || undefined,
        },
      });
      setForm({
        fullName: updated.fullName ?? "",
        phone: updated.phone ?? "",
        location: updated.location ?? "",
        headline: updated.headline ?? "",
        summary: updated.summary ?? "",
        linkedinUrl: updated.linkedinUrl ?? "",
        githubUrl: updated.githubUrl ?? "",
        portfolioUrl: updated.portfolioUrl ?? "",
      });
      setSuccess("Profile saved.");
    } catch (err) {
      setFormError(err instanceof ApiError ? err.message : "Failed to save profile.");
    } finally {
      setSaving(false);
    }
  }

  return (
    <ProtectedShell>
      <header className="mb-6">
        <h1 className="font-display text-3xl text-slate-900">Profile</h1>
        <p className="mt-1 text-slate-600">Keep your contact details and professional summary current.</p>
      </header>

      {loading ? <LoadingState /> : null}
      {error ? <ErrorState message={error} onRetry={() => void load()} /> : null}

      {!loading && !error ? (
        <form className="panel max-w-2xl space-y-4" onSubmit={onSubmit} noValidate>
          {(
            [
              ["fullName", "Full name", "text", true],
              ["phone", "Phone", "tel", false],
              ["location", "Location", "text", false],
              ["headline", "Headline", "text", false],
              ["linkedinUrl", "LinkedIn URL", "url", false],
              ["githubUrl", "GitHub URL", "url", false],
              ["portfolioUrl", "Portfolio URL", "url", false],
            ] as const
          ).map(([key, label, type, required]) => (
            <div key={key}>
              <label htmlFor={key} className="label">
                {label}
                {required ? <span className="text-rose-600"> *</span> : null}
              </label>
              <input
                id={key}
                name={key}
                type={type}
                required={required}
                value={(form[key] as string) ?? ""}
                onChange={(e) => updateField(key, e.target.value)}
                className="field"
              />
            </div>
          ))}
          <div>
            <label htmlFor="summary" className="label">
              Summary
            </label>
            <textarea
              id="summary"
              name="summary"
              rows={5}
              value={form.summary ?? ""}
              onChange={(e) => updateField("summary", e.target.value)}
              className="field"
            />
          </div>

          {formError ? (
            <p role="alert" aria-live="assertive" className="text-sm text-rose-700">
              {formError}
            </p>
          ) : null}
          {success ? (
            <p role="status" aria-live="polite" className="text-sm text-teal-800">
              {success}
            </p>
          ) : null}

          <button type="submit" className="btn-primary" disabled={saving}>
            {saving ? "Saving…" : "Save profile"}
          </button>
        </form>
      ) : null}
    </ProtectedShell>
  );
}
