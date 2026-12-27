import { Link, useParams } from "react-router-dom";
import { useState } from "react";
import { PageHeader } from "../../components/common/PageHeader";
import { EmptyState, ErrorState, LoadingState, SuccessNotice } from "../../components/common/StateViews";
import { StatusBadge } from "../../components/common/StatusBadge";
import { SCREENS } from "../../config/screens";
import { useApiQuery } from "../../hooks/useApiQuery";
import { alertService } from "../../services/alertService";
import { caseService } from "../../services/caseService";
import { toApiError } from "../../utils/errors";
import { formatDateTime } from "../../utils/format";
import { AlertTransactions } from "../alerts/AlertTransactions";

function LinkedAlert({ alertId }) {
  const { data, loading, error, reload } = useApiQuery(() => alertService.getAlertById(alertId), [alertId]);
  return (
    <section className="card" aria-label={`Alert ${alertId}`}>
      <h2 className="h3">
        <Link to={`/alerts/${encodeURIComponent(alertId)}`}>{alertId}</Link>
        {data && (
          <>
            {" "}
            · {data.alert.ruleName} <StatusBadge domain="severity" status={data.alert.severity} />
          </>
        )}
      </h2>
      {loading && <LoadingState label="Loading alert…" />}
      {error && <ErrorState error={error} title="Unable to load this alert" onRetry={reload} />}
      {data && (
        <>
          <p>{data.matches[0]?.explanation}</p>
          <AlertTransactions transactions={data.transactions} />
        </>
      )}
    </section>
  );
}

export function EvidencePage() {
  const { caseId } = useParams();
  return <CaseEvidence key={caseId} caseId={caseId} />;
}

function CaseEvidence({ caseId }) {
  const { data, loading, error, reload } = useApiQuery(() => caseService.getCase(caseId), [caseId]);
  const files = useApiQuery(() => caseService.listEvidenceFiles(caseId), [caseId]);
  const [updated, setUpdated] = useState(null);
  const [fileName, setFileName] = useState("");
  const [externalReference, setExternalReference] = useState("");
  const [declaredSha256, setDeclaredSha256] = useState("");
  const [busy, setBusy] = useState(false);
  const [saveError, setSaveError] = useState(null);
  const [notice, setNotice] = useState(false);
  const [selectedFile, setSelectedFile] = useState(null);
  const [documentId, setDocumentId] = useState("");
  const [fileError, setFileError] = useState(null);
  const [fileNotice, setFileNotice] = useState(false);
  const detail = updated ?? data;

  async function addEvidence(event) {
    event.preventDefault();
    setBusy(true);
    setSaveError(null);
    setNotice(false);
    try {
      const response = await caseService.addEvidence(caseId, {
        fileName: fileName.trim(), externalReference: externalReference.trim(),
        declaredSha256: declaredSha256.trim(), version: detail.summary.version,
      });
      setUpdated(response.data);
      setFileName("");
      setExternalReference("");
      setDeclaredSha256("");
      setNotice(true);
    } catch (err) {
      setSaveError(toApiError(err));
    } finally {
      setBusy(false);
    }
  }

  async function uploadFile(event) {
    event.preventDefault();
    if (!selectedFile) return;
    setBusy(true);
    setFileError(null);
    setFileNotice(false);
    try {
      await caseService.uploadEvidenceFile(caseId, selectedFile, detail.summary.version, documentId);
      event.target.reset();
      setSelectedFile(null);
      setDocumentId("");
      setUpdated(null);
      await Promise.all([reload(), files.reload()]);
      setFileNotice(true);
    } catch (err) {
      setFileError(toApiError(err));
    } finally {
      setBusy(false);
    }
  }

  async function downloadFile(doc, version) {
    setFileError(null);
    try {
      const response = await caseService.downloadEvidenceFile(caseId, doc.id, version.version);
      const url = URL.createObjectURL(response.data);
      const link = document.createElement("a");
      link.href = url;
      link.download = version.fileName;
      link.click();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (err) {
      setFileError(toApiError(err));
    }
  }
  return (
    <section className="page" aria-labelledby="page-title">
      <PageHeader
        title="Evidence"
        subtitle={SCREENS.evidence.purpose}
        breadcrumbs={[
          { label: "Cases", to: "/cases" },
          { label: caseId, to: `/investigations/${encodeURIComponent(caseId)}` },
          { label: "Evidence" },
        ]}
      />
      {loading && <LoadingState label="Loading case…" />}
      {error && <ErrorState error={error} title="Unable to open this case" onRetry={reload} />}
      {detail && (
        <div className="card">
          <h2>Stored evidence files</h2>
          <p>Files are private and verified against their stored checksum when downloaded. Maximum size: 10 MiB.</p>
          {fileNotice && <SuccessNotice>Evidence file uploaded.</SuccessNotice>}
          {fileError && <ErrorState title="Evidence file operation failed" error={fileError} />}
          {fileError?.status === 409 && <button className="btn btn--secondary" type="button" onClick={() => { setUpdated(null); setFileError(null); reload(); files.reload(); }}>Reload case</button>}
          {files.loading && <LoadingState label="Loading evidence files…" />}
          {files.error && <ErrorState title="Unable to load evidence files" error={files.error} onRetry={files.reload} />}
          {files.data?.length ? files.data.map((doc) => (
            <section key={doc.id}>
              <h3>Evidence {doc.id} ({doc.classification})</h3>
              <ul>{doc.versions.map((v) => (
                <li key={v.version}>
                  {v.fileName} — version {v.version} — {v.sizeBytes} bytes — {v.uploadedBy}, {formatDateTime(v.uploadedAt)}
                  {" "}<button className="btn btn--secondary" type="button" onClick={() => downloadFile(doc, v)}>Download</button>
                </li>
              ))}</ul>
            </section>
          )) : !files.loading && !files.error && <p>No evidence files uploaded.</p>}
          {detail.canAddEvidence && (
            <form onSubmit={uploadFile}>
              <label className="field" htmlFor="evidence-document">Evidence item
                <select id="evidence-document" className="input" value={documentId} onChange={(e) => setDocumentId(e.target.value)}>
                  <option value="">New evidence item</option>
                  {files.data?.map((doc) => <option key={doc.id} value={doc.id}>Evidence {doc.id}: {doc.versions.at(-1)?.fileName}</option>)}
                </select>
              </label>
              <label className="field" htmlFor="evidence-file">File
                <input id="evidence-file" type="file" required onChange={(e) => setSelectedFile(e.target.files[0] ?? null)} />
              </label>
              <button className="btn btn--secondary" disabled={busy || !selectedFile}>Upload file</button>
            </form>
          )}
        </div>
      )}
      {detail && (
        <div className="card">
          <h2>Evidence metadata</h2>
          <p>Metadata only: files are not uploaded or retrieved, and the declared checksum is not verified.</p>
          {notice && <SuccessNotice>Evidence metadata recorded.</SuccessNotice>}
          {saveError && <ErrorState title="Unable to record evidence" error={saveError} />}
          {saveError?.status === 409 && <button className="btn btn--secondary" type="button" onClick={() => { setUpdated(null); setSaveError(null); reload(); }}>Reload case</button>}
          {detail.evidence?.length ? (
            <ul>{detail.evidence.map((item) => <li key={item.id}>
              {item.fileName} — {item.externalReference} — {item.verificationStatus} — {item.addedByName}, {formatDateTime(item.addedAt)}
            </li>)}</ul>
          ) : <p>No evidence metadata recorded.</p>}
          {detail.canAddEvidence && (
            <form onSubmit={addEvidence}>
              <label className="field" htmlFor="evidence-name">File name
                <input id="evidence-name" className="input" required maxLength={255} value={fileName} onChange={(e) => setFileName(e.target.value)} />
              </label>
              <label className="field" htmlFor="evidence-reference">External reference
                <input id="evidence-reference" className="input" required maxLength={200} pattern="[A-Za-z0-9][A-Za-z0-9._:-]*"
                  value={externalReference} onChange={(e) => setExternalReference(e.target.value)} />
              </label>
              <label className="field" htmlFor="evidence-checksum">Declared SHA-256 checksum (64 hexadecimal characters)
                <input id="evidence-checksum" className="input" required pattern="[A-Fa-f0-9]{64}" maxLength={64}
                  value={declaredSha256} onChange={(e) => setDeclaredSha256(e.target.value)} />
              </label>
              <button className="btn btn--secondary" disabled={busy || !fileName.trim() || !externalReference.trim()}>Record metadata</button>
            </form>
          )}
        </div>
      )}
      {detail?.alerts.length === 0 && <EmptyState title="No alert is linked to this case." />}
      {detail?.alerts.map((a) => (
        <LinkedAlert key={a.id} alertId={a.alertId} />
      ))}
    </section>
  );
}
