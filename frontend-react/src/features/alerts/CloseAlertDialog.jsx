import { useId, useState } from "react";
import { Modal } from "../../components/common/Modal";
import { toApiError } from "../../utils/errors";

const MIN_RATIONALE = 20;

const OUTCOMES = [
  { value: "FALSE_POSITIVE", label: "False positive: the rule matched ordinary activity" },
  { value: "NO_CONCERN", label: "No concern: reviewed and explained" },
];

/** Closes an alert that doesn't need a case, with an outcome and a written reason. */
export function CloseAlertDialog({ onSubmit, onClose }) {
  const ids = { outcome: useId(), rationale: useId() };
  const [outcome, setOutcome] = useState("");
  const [rationale, setRationale] = useState("");
  const [touched, setTouched] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  const outcomeError = outcome ? null : "Choose an outcome.";
  const rationaleError = rationale.trim().length < MIN_RATIONALE ? `Write at least ${MIN_RATIONALE} characters.` : null;

  async function handleSubmit(event) {
    event.preventDefault();
    setTouched(true);
    if (outcomeError || rationaleError) return;
    setBusy(true);
    setError(null);
    try {
      await onSubmit({ outcome, rationale: rationale.trim() });
    } catch (err) {
      setError(toApiError(err).message);
      setBusy(false);
    }
  }

  return (
    <Modal open title="Close alert" onClose={onClose} busy={busy}>
      <form onSubmit={handleSubmit} noValidate>
        <p>If the activity still looks suspicious, open a case instead.</p>
        <div className="field">
          <label className="field__label" htmlFor={ids.outcome}>
            Outcome
          </label>
          <select
            id={ids.outcome}
            className="input"
            value={outcome}
            onChange={(e) => setOutcome(e.target.value)}
            aria-invalid={touched && !!outcomeError}
          >
            <option value="">Choose an outcome…</option>
            {OUTCOMES.map((o) => (
              <option key={o.value} value={o.value}>
                {o.label}
              </option>
            ))}
          </select>
          {touched && outcomeError && <span className="field__error">{outcomeError}</span>}
        </div>
        <div className="field">
          <label className="field__label" htmlFor={ids.rationale}>
            Rationale (kept with the alert)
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
            {busy ? "Closing…" : "Close alert"}
          </button>
        </div>
      </form>
    </Modal>
  );
}
