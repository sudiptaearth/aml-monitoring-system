import { useId, useState } from "react";
import { Modal } from "./Modal";
import { useAuth } from "../../hooks/useAuth";

const MIN_RATIONALE = 20;

/**
 * Records a sensitive decision (§12): a decision option, a reason code and a
 * written rationale are required, and the action is only offered to users with
 * one of `requiredRoles`. The backend re-checks permission and state.
 *
 * options: [{ value, label }]; reasonCodes: [{ value, label }]
 * onSubmit({ decision, reasonCode, rationale }) may return a promise.
 */
export function DecisionDialog({
  open,
  title = "Record decision",
  subject,
  options,
  reasonCodes = [],
  requiredRoles,
  onSubmit,
  onCancel,
}) {
  const { hasAnyRole } = useAuth();
  const ids = { decision: useId(), reason: useId(), rationale: useId() };
  const [decision, setDecision] = useState("");
  const [reasonCode, setReasonCode] = useState("");
  const [rationale, setRationale] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [touched, setTouched] = useState(false);

  const permitted = hasAnyRole(requiredRoles);
  const errors = {
    decision: !decision ? "Choose a decision." : null,
    reasonCode: reasonCodes.length > 0 && !reasonCode ? "Choose a reason code." : null,
    rationale:
      rationale.trim().length < MIN_RATIONALE ? `Write a rationale of at least ${MIN_RATIONALE} characters.` : null,
  };
  const valid = !errors.decision && !errors.reasonCode && !errors.rationale;

  function reset() {
    setDecision("");
    setReasonCode("");
    setRationale("");
    setError(null);
    setTouched(false);
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setTouched(true);
    if (!valid || !permitted) return;
    setBusy(true);
    setError(null);
    try {
      await onSubmit?.({ decision, reasonCode: reasonCode || undefined, rationale: rationale.trim() });
      reset();
    } catch (err) {
      setError(err?.message || "The decision could not be recorded.");
    } finally {
      setBusy(false);
    }
  }

  function handleCancel() {
    reset();
    onCancel?.();
  }

  return (
    <Modal open={open} title={title} onClose={handleCancel} busy={busy}>
      {!permitted ? (
        <>
          <p role="alert">You do not have permission to record this decision.</p>
          <div className="modal__footer">
            <button type="button" className="btn btn--secondary" onClick={handleCancel}>
              Close
            </button>
          </div>
        </>
      ) : (
        <form onSubmit={handleSubmit} noValidate>
          {subject && <p className="muted">{subject}</p>}
          <fieldset className="field">
            <legend className="field__label">Decision</legend>
            {options.map((opt) => (
              <label key={opt.value} className="radio">
                <input
                  type="radio"
                  name={ids.decision}
                  value={opt.value}
                  checked={decision === opt.value}
                  onChange={() => setDecision(opt.value)}
                />
                {opt.label}
              </label>
            ))}
            {touched && errors.decision && <p className="field__error">{errors.decision}</p>}
          </fieldset>
          {reasonCodes.length > 0 && (
            <div className="field">
              <label className="field__label" htmlFor={ids.reason}>
                Reason code
              </label>
              <select
                id={ids.reason}
                className="input"
                value={reasonCode}
                onChange={(e) => setReasonCode(e.target.value)}
                aria-invalid={touched && !!errors.reasonCode}
              >
                <option value="">Select…</option>
                {reasonCodes.map((rc) => (
                  <option key={rc.value} value={rc.value}>
                    {rc.label}
                  </option>
                ))}
              </select>
              {touched && errors.reasonCode && <span className="field__error">{errors.reasonCode}</span>}
            </div>
          )}
          <div className="field">
            <label className="field__label" htmlFor={ids.rationale}>
              Rationale (required)
            </label>
            <textarea
              id={ids.rationale}
              className="input"
              rows={5}
              value={rationale}
              onChange={(e) => setRationale(e.target.value)}
              aria-invalid={touched && !!errors.rationale}
            />
            {touched && errors.rationale && <span className="field__error">{errors.rationale}</span>}
          </div>
          {error && (
            <p className="field__error" role="alert">
              {error}
            </p>
          )}
          <div className="modal__footer">
            <button type="button" className="btn btn--secondary" onClick={handleCancel} disabled={busy}>
              Cancel
            </button>
            <button type="submit" className="btn btn--primary" disabled={busy}>
              {busy ? "Recording…" : "Record decision"}
            </button>
          </div>
        </form>
      )}
    </Modal>
  );
}
