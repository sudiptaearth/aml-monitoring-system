import { useState } from "react";
import { formatDateTime } from "../../utils/format";

const PREVIEWABLE = new Set(["application/pdf", "image/png", "image/jpeg", "text/plain"]);

/**
 * Authorized evidence access with safe preview and metadata (§12, §10).
 * - Nothing is fetched until the user asks to preview, and only through
 *   `loadPreview(evidence)`, which must call the backend (which checks access
 *   and writes an evidence access log) and return a short-lived blob URL.
 * - Previews render in a sandboxed iframe with no scripts; types outside an
 *   allow-list are never previewed inline.
 * - Checksum, version, classification and provenance are always shown.
 */
export function EvidenceViewer({ evidence, canView = false, loadPreview }) {
  const [preview, setPreview] = useState({ url: null, loading: false, error: null });

  if (!evidence) return <p className="muted">Select an evidence item to see its details.</p>;
  const previewable = PREVIEWABLE.has(evidence.contentType);

  async function handlePreview() {
    setPreview({ url: null, loading: true, error: null });
    try {
      const url = await loadPreview(evidence);
      setPreview({ url, loading: false, error: null });
    } catch (err) {
      setPreview({ url: null, loading: false, error: err?.message || "Preview is not available." });
    }
  }

  return (
    <section className="evidence" aria-label={`Evidence ${evidence.evidenceId}`}>
      <dl className="meta-grid">
        <dt>Evidence ID</dt>
        <dd>{evidence.evidenceId}</dd>
        <dt>File</dt>
        <dd>{evidence.fileName ?? "—"}</dd>
        <dt>Classification</dt>
        <dd>{evidence.classification ?? "—"}</dd>
        <dt>Version</dt>
        <dd>{evidence.version ?? "—"}</dd>
        <dt>Source</dt>
        <dd>{evidence.source ?? "—"}</dd>
        <dt>Uploaded</dt>
        <dd>
          {formatDateTime(evidence.uploadedAt)}
          {evidence.uploadedBy && <> by {evidence.uploadedBy}</>}
        </dd>
        <dt>Checksum (SHA-256)</dt>
        <dd>
          <code className="wrap">{evidence.checksum ?? "—"}</code>
        </dd>
      </dl>

      {!canView ? (
        <p className="notice" role="note">
          You do not have access to view this evidence. Its metadata is shown for provenance only.
        </p>
      ) : !previewable ? (
        <p className="notice" role="note">
          This file type cannot be previewed safely in the browser. Request a controlled download.
        </p>
      ) : preview.url ? (
        <iframe
          className="evidence__frame"
          title={`Preview of ${evidence.fileName ?? evidence.evidenceId}`}
          src={preview.url}
          sandbox=""
          referrerPolicy="no-referrer"
        />
      ) : (
        <button type="button" className="btn btn--secondary" onClick={handlePreview} disabled={preview.loading || !loadPreview}>
          {preview.loading ? "Loading preview…" : "Preview (access is logged)"}
        </button>
      )}
      {preview.error && (
        <p className="field__error" role="alert">
          {preview.error}
        </p>
      )}
    </section>
  );
}
