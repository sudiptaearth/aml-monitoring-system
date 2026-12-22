import { useId, useState } from "react";
import { Modal } from "./Modal";

/**
 * Confirmation for high-impact actions (§12). `onConfirm` may return a promise;
 * the dialog stays open and disables its buttons until it settles.
 * Set `confirmText` to make the user type a value (e.g. a rule code) first.
 */
export function ConfirmDialog({
  open,
  title,
  message,
  confirmLabel = "Confirm",
  cancelLabel = "Cancel",
  tone = "danger",
  confirmText,
  onConfirm,
  onCancel,
}) {
  const messageId = useId();
  const [typed, setTyped] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  const blocked = confirmText ? typed.trim() !== confirmText : false;

  async function handleConfirm() {
    setBusy(true);
    setError(null);
    try {
      await onConfirm?.();
      setTyped("");
    } catch (err) {
      setError(err?.message || "The action could not be completed.");
    } finally {
      setBusy(false);
    }
  }

  function handleCancel() {
    setTyped("");
    setError(null);
    onCancel?.();
  }

  return (
    <Modal
      open={open}
      title={title}
      onClose={handleCancel}
      busy={busy}
      describedBy={messageId}
      footer={
        <>
          <button type="button" className="btn btn--secondary" onClick={handleCancel} disabled={busy}>
            {cancelLabel}
          </button>
          <button
            type="button"
            className={`btn btn--${tone === "danger" ? "danger" : "primary"}`}
            onClick={handleConfirm}
            disabled={busy || blocked}
          >
            {busy ? "Working…" : confirmLabel}
          </button>
        </>
      }
    >
      <div id={messageId}>{message}</div>
      {confirmText && (
        <label className="field">
          <span className="field__label">
            Type <code>{confirmText}</code> to confirm
          </span>
          <input className="input" value={typed} onChange={(e) => setTyped(e.target.value)} autoComplete="off" />
        </label>
      )}
      {error && (
        <p className="field__error" role="alert">
          {error}
        </p>
      )}
    </Modal>
  );
}
