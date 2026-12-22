import { useId, useState } from "react";
import { Modal } from "../../components/common/Modal";
import { getStatusMeta } from "../../components/common/StatusBadge";
import { toApiError } from "../../utils/errors";
import { ACTION_LABELS, humanize } from "../cases/caseLabels";

const MIN_RATIONALE = 20;

/** Confirms one status change. `transition` is an entry of the case's allowedTransitions. */
export function StatusChangeDialog({ transition, onSubmit, onClose }) {
  const ids = { reason: useId(), rationale: useId() };
  const [reasonCode, setReasonCode] = useState("");
  const [rationale, setRationale] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [touched, setTouched] = useState(false);

  const needsReason = transition.reasonCodes.length > 0;
  const reasonError = needsReason && !reasonCode ? "Choose a reason." : null;
  const rationaleError =
    transition.rationaleRequired && rationale.trim().length < MIN_RATIONALE
      ? `Write at least ${MIN_RATIONALE} characters.`
      : null;

  async function handleSubmit(event) {
    event.preventDefault();
    setTouched(true);
    if (reasonError || rationaleError) return;
    setBusy(true);
    setError(null);
    try {
      await onSubmit({ toStatus: transition.toStatus, reasonCode: reasonCode || null, rationale: rationale.trim() || null });
    } catch (err) {
      setError(toApiError(err).message);
      setBusy(false);
    }
  }

  return (
    <Modal open title={ACTION_LABELS[transition.action] ?? humanize(transition.action)} onClose={onClose} busy={busy}>
      <form onSubmit={handleSubmit} noValidate>
        <p>The case moves to “{getStatusMeta("case", transition.toStatus).label}”.</p>
        {needsReason && (
          <div className="field">
            <label className="field__label" htmlFor={ids.reason}>
              Reason (recorded in the audit trail)
            </label>
            <select
              id={ids.reason}
              className="input"
              value={reasonCode}
              onChange={(e) => setReasonCode(e.target.value)}
              aria-invalid={touched && !!reasonError}
            >
              <option value="">Choose a reason…</option>
              {transition.reasonCodes.map((code) => (
                <option key={code} value={code}>
                  {humanize(code)}
                </option>
              ))}
            </select>
            {touched && reasonError && <span className="field__error">{reasonError}</span>}
          </div>
        )}
        {transition.rationaleRequired && (
          <div className="field">
            <label className="field__label" htmlFor={ids.rationale}>
              Rationale (kept with the case)
            </label>
            <textarea
              id={ids.rationale}
              className="input"
              rows={4}
              maxLength={2000}
              value={rationale}
              onChange={(e) => setRationale(e.target.value)}
              aria-invalid={touched && !!rationaleError}
            />
            {touched && rationaleError && <span className="field__error">{rationaleError}</span>}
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
          <button type="submit" className="btn btn--primary" disabled={busy}>
            {busy ? "Saving…" : "Confirm"}
          </button>
        </div>
      </form>
    </Modal>
  );
}
