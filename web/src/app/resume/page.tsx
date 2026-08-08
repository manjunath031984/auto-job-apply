"use client";

import { FormEvent, useCallback, useEffect, useState } from "react";
import { ProtectedShell } from "@/components/ProtectedShell";
import { EmptyState, ErrorState, LoadingState } from "@/components/StateViews";
import { apiFetch, ApiError } from "@/lib/api";
import type { Resume } from "@/lib/types";

export default function ResumePage() {
  const [loading, setLoading] = useState(true);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [uploadError, setUploadError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [resumes, setResumes] = useState<Resume[]>([]);
  const [title, setTitle] = useState("");
  const [file, setFile] = useState<File | null>(null);
  const [primary, setPrimary] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setResumes(await apiFetch<Resume[]>("/resumes"));
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Failed to load resumes.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  async function onUpload(event: FormEvent) {
    event.preventDefault();
    setUploadError(null);
    setSuccess(null);
    if (!file) {
      setUploadError("Choose a resume file to upload.");
      return;
    }

    const formData = new FormData();
    formData.append("file", file);
    if (title.trim()) formData.append("title", title.trim());
    if (primary) formData.append("primary", "true");

    setUploading(true);
    try {
      await apiFetch<Resume>("/resumes/upload", { method: "POST", formData });
      setFile(null);
      setTitle("");
      setPrimary(false);
      setSuccess("Resume uploaded and queued for processing.");
      await load();
    } catch (err) {
      setUploadError(err instanceof ApiError ? err.message : "Upload failed.");
    } finally {
      setUploading(false);
    }
  }

  return (
    <ProtectedShell>
      <header className="mb-6">
        <h1 className="font-display text-3xl text-slate-900">Resumes</h1>
        <p className="mt-1 text-slate-600">Upload and manage the resumes used for matching and customization.</p>
      </header>

      <section aria-labelledby="upload-heading" className="panel mb-6 max-w-2xl">
        <h2 id="upload-heading" className="font-display text-xl text-slate-900">
          Upload resume
        </h2>
        <form className="mt-4 space-y-4" onSubmit={onUpload} noValidate>
          <div>
            <label htmlFor="resume-title" className="label">
              Title (optional)
            </label>
            <input
              id="resume-title"
              className="field"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
            />
          </div>
          <div>
            <label htmlFor="resume-file" className="label">
              File <span className="text-rose-600">*</span>
            </label>
            <input
              id="resume-file"
              type="file"
              accept=".pdf,.doc,.docx,.txt"
              className="field"
              onChange={(e) => setFile(e.target.files?.[0] ?? null)}
              required
            />
          </div>
          <div className="flex items-center gap-2">
            <input
              id="resume-primary"
              type="checkbox"
              checked={primary}
              onChange={(e) => setPrimary(e.target.checked)}
              className="h-4 w-4 rounded border-slate-300 text-teal-700 focus:ring-teal-600"
            />
            <label htmlFor="resume-primary" className="text-sm text-slate-700">
              Set as primary resume
            </label>
          </div>
          {uploadError ? (
            <p role="alert" aria-live="assertive" className="text-sm text-rose-700">
              {uploadError}
            </p>
          ) : null}
          {success ? (
            <p role="status" aria-live="polite" className="text-sm text-teal-800">
              {success}
            </p>
          ) : null}
          <button type="submit" className="btn-primary" disabled={uploading}>
            {uploading ? "Uploading…" : "Upload"}
          </button>
        </form>
      </section>

      {loading ? <LoadingState /> : null}
      {error ? <ErrorState message={error} onRetry={() => void load()} /> : null}

      {!loading && !error ? (
        resumes.length === 0 ? (
          <EmptyState title="No resumes" message="Upload a resume to start matching." />
        ) : (
          <ul className="grid gap-4 sm:grid-cols-2">
            {resumes.map((resume) => (
              <li key={resume.id} className="panel">
                <p className="font-medium text-slate-900">{resume.title}</p>
                <p className="mt-1 text-sm text-slate-600">
                  Status: {resume.status}
                  {resume.primary ? " · Primary" : ""}
                </p>
                {resume.originalFilename ? (
                  <p className="mt-1 text-sm text-slate-500">{resume.originalFilename}</p>
                ) : null}
                {resume.failureReason ? (
                  <p className="mt-2 text-sm text-rose-700">{resume.failureReason}</p>
                ) : null}
              </li>
            ))}
          </ul>
        )
      ) : null}
    </ProtectedShell>
  );
}
