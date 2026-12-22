import { useId, useState } from "react";
import { Modal } from "../../components/common/Modal";
import { caseService } from "../../services/caseService";
import { toApiError } from "../../utils/errors";
import { PRIORITIES, humanize } from "./caseLabels";

const REFERENCE = /^[A-Za-z0-9-]{1,40}$/;
const REFERENCE_HINT = "Use letters, digits and hyphens only (40 at most).";

/**
 * Opens a case. Mount it only while open, so each use starts from `initial`
 * ({ alertId, customerId, priority }, for example from an alert).
 */
export function CreateCaseDialog({ initial = {}, onCreated, onClose }) {
  const ids = { title: useId(), priority: useId(), alert: useId(), customer: useId() };
  const [title, setTitle] = useState(initial.alertId ? `Review of alert ${initial.alertId}` : "");
  const [priority, setPriority] = useState(PRIORITIES.includes(initial.priority) ? initial.priority : "MEDIUM");
  const [alertId, setAlertId] = useState(initial.alertId ?? "");
  const [customerId, setCustomerId] = useState(initial.customerId ?? "");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [touched, setTouched] = useState(false);

  const errors = {
    title: title.trim() ? null : "Enter a title.",
    alertId: !alertId.trim() || REFERENCE.test(alertId.trim()) ? null : REFERENCE_HINT,
    customerId: !customerId.trim() || REFERENCE.test(customerId.trim()) ? null : REFERENCE_HINT,
  };

  async function handleSubmit(event) {
    event.preventDefault();
    setTouched(true);
    if (Object.values(errors).some(Boolean)) return;
    setBusy(true);
    setError(null);
    try {
      const { data } = await caseService.createCase({
        title: title.trim(),
        priority,
        alertId: alertId.trim() || null,
        customerId: customerId.trim() || null,
      });
      onCreated(data.summary);
    } catch (err) {
      const { status, message } = toApiError(err);
      setError(status === 409 ? "This alert already has an open case. Find it on the Cases page by its alert ID." : message);
      setBusy(false);
    }
  }

  return (
    <Modal open title="New case" onClose={onClose} busy={busy}>
      <form onSubmit={handleSubmit} noValidate>
        <div className="field">
          <label className="field__label" htmlFor={ids.title}>
            Title
          </label>
          <input
            id={ids.title}
            className="input"
            maxLength={200}
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            aria-invalid={touched && !!errors.title}
            data-autofocus
          />
          {touched && errors.title && <span className="field__error">{errors.title}</span>}
        </div>
        <div className="field">
          <label className="field__label" htmlFor={ids.priority}>
            Priority
          </label>
          <select id={ids.priority} className="input" value={priority} onChange={(e) => setPriority(e.target.value)}>
            {PRIORITIES.map((p) => (
              <option key={p} value={p}>
                {humanize(p)}
              </option>
            ))}
          </select>
        </div>
        <div className="field">
          <label className="field__label" htmlFor={ids.alert}>
            Alert ID (optional)
          </label>
          <input
            id={ids.alert}
            className="input"
            value={alertId}
            onChange={(e) => setAlertId(e.target.value)}
            aria-invalid={touched && !!errors.alertId}
          />
          {touched && errors.alertId && <span className="field__error">{errors.alertId}</span>}
        </div>
        <div className="field">
          <label className="field__label" htmlFor={ids.customer}>
            Customer ID (optional)
          </label>
          <input
            id={ids.customer}
            className="input"
            value={customerId}
            onChange={(e) => setCustomerId(e.target.value)}
            aria-invalid={touched && !!errors.customerId}
          />
          {touched && errors.customerId && <span className="field__error">{errors.customerId}</span>}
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
            {busy ? "Opening…" : "Open case"}
          </button>
        </div>
      </form>
    </Modal>
  );
}
