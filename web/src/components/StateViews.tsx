import type { ReactNode } from "react";

type StateProps = {
  title?: string;
  message?: string;
};

export function LoadingState({ title = "Loading", message = "Please wait…" }: StateProps) {
  return (
    <div
      role="status"
      aria-live="polite"
      className="rounded-xl border border-slate-200/80 bg-white/70 px-6 py-10 text-center shadow-sm backdrop-blur"
    >
      <div className="mx-auto mb-3 h-8 w-8 animate-spin rounded-full border-2 border-teal-600 border-t-transparent" />
      <p className="font-display text-lg text-slate-800">{title}</p>
      <p className="mt-1 text-sm text-slate-600">{message}</p>
    </div>
  );
}

export function ErrorState({
  title = "Something went wrong",
  message = "An unexpected error occurred.",
  onRetry,
}: StateProps & { onRetry?: () => void }) {
  return (
    <div
      role="alert"
      aria-live="assertive"
      className="rounded-xl border border-rose-200 bg-rose-50/90 px-6 py-8 text-center"
    >
      <p className="font-display text-lg text-rose-900">{title}</p>
      <p className="mt-2 text-sm text-rose-800">{message}</p>
      {onRetry ? (
        <button
          type="button"
          onClick={onRetry}
          className="mt-4 rounded-lg bg-rose-700 px-4 py-2 text-sm font-medium text-white hover:bg-rose-800 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-rose-700"
        >
          Try again
        </button>
      ) : null}
    </div>
  );
}

export function EmptyState({
  title = "Nothing here yet",
  message = "There is no data to show.",
  action,
}: StateProps & { action?: ReactNode }) {
  return (
    <div
      role="status"
      className="rounded-xl border border-dashed border-slate-300 bg-white/60 px-6 py-10 text-center"
    >
      <p className="font-display text-lg text-slate-800">{title}</p>
      <p className="mt-2 text-sm text-slate-600">{message}</p>
      {action ? <div className="mt-4">{action}</div> : null}
    </div>
  );
}
