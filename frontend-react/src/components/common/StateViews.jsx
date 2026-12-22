import { NOT_AVAILABLE_YET } from "../../utils/errors";

// Standard loading, empty, error and success states (§17 UI standards).
export function LoadingState({ label = "Loading…", fullPage = false }) {
  return (
    <div className={`state state--loading${fullPage ? " state--full" : ""}`} role="status" aria-live="polite">
      <span className="spinner" aria-hidden="true" />
      <span>{label}</span>
    </div>
  );
}

export function EmptyState({ title = "Nothing to show", children }) {
  return (
    <div className="state state--empty">
      <p className="state__title">{title}</p>
      {children && <div className="state__body">{children}</div>}
    </div>
  );
}

// Shows only the safe message and the correlation ID; never raw server output.
export function ErrorState({ error, title = "Something went wrong", onRetry }) {
  if (error?.code === NOT_AVAILABLE_YET) {
    return <EmptyState title="Not available yet">{error.message}</EmptyState>;
  }
  const message = error?.message || "Please try again.";
  return (
    <div className="state state--error" role="alert">
      <p className="state__title">{title}</p>
      <p>{message}</p>
      {error?.correlationId && (
        <p className="state__meta">
          Reference: <code>{error.correlationId}</code>
        </p>
      )}
      {onRetry && (
        <button type="button" className="btn btn--secondary" onClick={onRetry}>
          Try again
        </button>
      )}
    </div>
  );
}

export function SuccessNotice({ children }) {
  return (
    <div className="state state--success" role="status" aria-live="polite">
      {children}
    </div>
  );
}
