import { useId, useState } from "react";
import { Modal } from "../../components/common/Modal";
import { parameterLabel } from "../../components/common/RuleParameters";
import { toApiError } from "../../utils/errors";

const MIN_REASON = 10;

/** Every number in the parameters as { path, label, value }; thresholds may be nested per currency. */
function numericFields(parameters, path = []) {
  return Object.entries(parameters).flatMap(([name, value]) => {
    const here = [...path, name];
    if (value !== null && typeof value === "object") return numericFields(value, here);
    if (typeof value !== "number") return [];
    return [{ path: here, label: here.map((p, i) => (i === 0 ? parameterLabel(p) : p)).join(" "), value }];
  });
}

function withValue(parameters, [name, ...rest], value) {
  return { ...parameters, [name]: rest.length === 0 ? value : withValue(parameters[name], rest, value) };
}

/** Proposes new thresholds for a rule. They apply only after someone else approves them. */
export function ProposeRuleChangeDialog({ rule, onSubmit, onClose }) {
  const baseId = useId();
  const fields = numericFields(rule.parameters);
  const [values, setValues] = useState(() => fields.map((f) => String(f.value)));
  const [reason, setReason] = useState("");
  const [touched, setTouched] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  const invalid = values.map((v) => !(v.trim() !== "" && Number(v) > 0));
  const changed = values.some((v, i) => Number(v) !== fields[i].value);
  const reasonError = reason.trim().length < MIN_REASON ? `Write at least ${MIN_REASON} characters.` : null;

  async function handleSubmit(event) {
    event.preventDefault();
    setTouched(true);
    if (invalid.some(Boolean) || !changed || reasonError) return;
    setBusy(true);
    setError(null);
    try {
      const parameters = fields.reduce((all, f, i) => withValue(all, f.path, Number(values[i])), rule.parameters);
      await onSubmit({ parameters, reason: reason.trim() });
    } catch (err) {
      setError(toApiError(err).message);
      setBusy(false);
    }
  }

  return (
    <Modal open title={`Change thresholds of ${rule.ruleCode}`} onClose={onClose} busy={busy}>
      <form onSubmit={handleSubmit} noValidate>
        <p>The rule keeps its current thresholds until someone else approves the change.</p>
        {fields.map((f, i) => (
          <div className="field" key={f.path.join(".")}>
            <label className="field__label" htmlFor={`${baseId}-${i}`}>
              {f.label}
            </label>
            <input
              id={`${baseId}-${i}`}
              className="input"
              type="number"
              min="0"
              step="any"
              value={values[i]}
              onChange={(e) => setValues(values.map((v, j) => (j === i ? e.target.value : v)))}
              aria-invalid={touched && invalid[i]}
            />
            {touched && invalid[i] && <span className="field__error">Enter a number above zero.</span>}
          </div>
        ))}
        <div className="field">
          <label className="field__label" htmlFor={`${baseId}-reason`}>
            Reason for the change
          </label>
          <textarea
            id={`${baseId}-reason`}
            className="input"
            rows={3}
            maxLength={500}
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            aria-invalid={touched && !!reasonError}
          />
          {touched && reasonError && <span className="field__error">{reasonError}</span>}
        </div>
        {touched && !changed && (
          <p className="field__error" role="alert">
            Change at least one threshold.
          </p>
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
            {busy ? "Sending…" : "Send for approval"}
          </button>
        </div>
      </form>
    </Modal>
  );
}
