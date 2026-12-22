import { useId, useState } from "react";
import { Modal } from "./Modal";
import { ErrorState, LoadingState } from "./StateViews";
import { ROLE_LABELS } from "../../config/roles";
import { useApiQuery } from "../../hooks/useApiQuery";
import { toApiError } from "../../utils/errors";

/** Hands an alert or a case to someone. `loadPeople` returns who may own it. */
export function AssignDialog({ title, loadPeople, currentOwnerId, onSubmit, onClose }) {
  const id = useId();
  const people = useApiQuery(() => loadPeople(), []);
  const [assigneeId, setAssigneeId] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  async function handleSubmit(event) {
    event.preventDefault();
    if (!assigneeId) {
      setError("Choose a person.");
      return;
    }
    setBusy(true);
    setError(null);
    try {
      await onSubmit(assigneeId);
    } catch (err) {
      setError(toApiError(err).message);
      setBusy(false);
    }
  }

  return (
    <Modal open title={title} onClose={onClose} busy={busy}>
      <form onSubmit={handleSubmit} noValidate>
        {people.loading && <LoadingState label="Loading people…" />}
        {people.error && <ErrorState error={people.error} title="Unable to load people" onRetry={people.reload} />}
        {people.data && (
          <div className="field">
            <label className="field__label" htmlFor={id}>
              Assign to
            </label>
            <select id={id} className="input" value={assigneeId} onChange={(e) => setAssigneeId(e.target.value)}>
              <option value="">Choose a person…</option>
              {people.data
                .filter((p) => p.userId !== currentOwnerId)
                .map((p) => (
                  <option key={p.userId} value={p.userId}>
                    {p.displayName} ({ROLE_LABELS[p.role] ?? p.role})
                  </option>
                ))}
            </select>
          </div>
        )}
        {error && (
          <p className="field__error" role="alert">
            {error}
          </p>
        )}
        <div className="modal__footer">
          <button type="button" className="btn btn--secondary" onClick={onClose} disabled={busy}>
            Cancel
          </button>
          <button type="submit" className="btn btn--primary" disabled={busy || !people.data}>
            {busy ? "Assigning…" : "Assign"}
          </button>
        </div>
      </form>
    </Modal>
  );
}
