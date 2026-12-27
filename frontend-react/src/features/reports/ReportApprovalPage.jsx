import { useRef, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { PageHeader } from "../../components/common/PageHeader";
import { ErrorState, LoadingState } from "../../components/common/StateViews";
import { ROLES, ROLE_GROUPS } from "../../config/roles";
import { useApiQuery } from "../../hooks/useApiQuery";
import { useAuth } from "../../hooks/useAuth";
import { withIdempotencyKey } from "../../services/apiClient";
import { reportService } from "../../services/reportService";
import { toApiError } from "../../utils/errors";
import { formatDateTime } from "../../utils/format";

export function ReportApprovalPage() {
  const { reportId } = useParams();
  return <ReportDetail key={reportId} reportId={reportId} />;
}

function ReportDetail({ reportId }) {
  const navigate = useNavigate();
  const { user, hasAnyRole } = useAuth();
  const loaded = useApiQuery(() => reportService.get(reportId), [reportId]);
  const [updated, setUpdated] = useState(null);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const [reason, setReason] = useState("");
  const [reference, setReference] = useState("");
  const amendmentConfig = useRef(null);
  const report = updated ?? loaded.data;
  const breadcrumbs = [{ label: "Reports", to: "/reports" }, { label: reportId }];

  async function change(action, extra = {}) {
    setBusy(true);
    setError(null);
    try {
      if (action === "amend") {
        amendmentConfig.current ??= withIdempotencyKey();
        const { data } = await reportService.amend(reportId, report.version, amendmentConfig.current);
        navigate(`/reports/${encodeURIComponent(data.reportId)}`);
      } else {
        const { data } = await reportService.transition(reportId, action, { version: report.version, ...extra });
        setUpdated(data);
        setReason("");
        setReference("");
      }
    } catch (err) {
      setError(toApiError(err));
    } finally {
      setBusy(false);
    }
  }

  async function edit(values) {
    setBusy(true);
    setError(null);
    try {
      const { data } = await reportService.edit(reportId, { version: report.version, ...values });
      setUpdated(data);
    } catch (err) {
      setError(toApiError(err));
    } finally {
      setBusy(false);
    }
  }

  async function exportReport(format) {
    setBusy(true);
    setError(null);
    try {
      const { data } = await (format === "pdf" ? reportService.exportPdf(reportId) : reportService.exportCsv(reportId));
      const url = URL.createObjectURL(data);
      try {
        const anchor = document.createElement("a");
        anchor.href = url;
        anchor.download = `${reportId}.${format}`;
        anchor.click();
      } finally {
        URL.revokeObjectURL(url);
      }
    } catch (err) {
      setError(toApiError(err));
    } finally {
      setBusy(false);
    }
  }

  const preparer = report && hasAnyRole(ROLE_GROUPS.REVIEWERS) && user?.userId === report.preparedBy;
  const manager = hasAnyRole([ROLES.COMPLIANCE_MANAGER]);
  return (
    <section className="page" aria-labelledby="page-title">
      <PageHeader title={report?.title ?? `Report ${reportId}`} breadcrumbs={breadcrumbs} />
      {!report && (loaded.error
        ? <ErrorState title="Unable to load report" error={loaded.error} onRetry={loaded.reload} />
        : <LoadingState label="Loading report…" />)}
      {report && (
        <>
          <div className="card">
            <p><strong>ID:</strong> {report.reportId}</p>
            <p><strong>Type:</strong> {report.type.replaceAll("_", " ")}</p>
            <p><strong>Status:</strong> {report.status.replaceAll("_", " ")}</p>
            <p><strong>Case:</strong> {report.caseId ?? "None"}</p>
            <p><strong>Prepared by:</strong> {report.preparedByName || report.preparedBy}</p>
            {report.previousReportId && <p><strong>Amends:</strong> <Link to={`/reports/${encodeURIComponent(report.previousReportId)}`}>{report.previousReportId}</Link></p>}
            {report.submissionReference && <p><strong>Submission reference:</strong> {report.submissionReference}</p>}
            {report.acknowledgementReference && <p><strong>Acknowledgement reference:</strong> {report.acknowledgementReference}</p>}
            <p><strong>Narrative:</strong></p>
            <p style={{ whiteSpace: "pre-wrap" }}>{report.narrative}</p>
          </div>
          {error && <ErrorState title="Unable to update report" error={error} />}
          {hasAnyRole([ROLES.COMPLIANCE_MANAGER, ROLES.AUDITOR]) && ["APPROVED", "SUBMITTED", "ACKNOWLEDGED", "AMENDED"].includes(report.status) && (
            <div>
              <button type="button" className="btn btn--secondary" disabled={busy} onClick={() => exportReport("csv")}>Export CSV</button>
              <button type="button" className="btn btn--secondary" disabled={busy} onClick={() => exportReport("pdf")}>Export PDF</button>
            </div>
          )}
          {error?.status === 409 && <button className="btn btn--secondary" type="button" onClick={() => { setUpdated(null); setError(null); loaded.reload(); }}>Reload report</button>}
          {preparer && ["DRAFT", "RETURNED"].includes(report.status) && (
            <EditForm key={`${report.reportId}-${report.version}`} report={report} busy={busy} onSave={edit} />
          )}
          {preparer && report.status === "DRAFT" && <button className="btn btn--primary" disabled={busy} onClick={() => change("validate")}>Validate</button>}
          {preparer && report.status === "VALIDATED" && <button className="btn btn--primary" disabled={busy} onClick={() => change("submit-review")}>Submit for review</button>}
          {manager && report.status === "PENDING_APPROVAL" && user?.userId !== report.preparedBy && (
            <div className="card">
              <button className="btn btn--primary" disabled={busy} onClick={() => change("approve")}>Approve</button>
              <form onSubmit={(event) => { event.preventDefault(); change("return", { reason: reason.trim() }); }}>
                <label className="field" htmlFor="return-reason">Return reason (at least 10 characters)
                  <textarea id="return-reason" className="input" minLength={10} maxLength={2000} required value={reason} onChange={(e) => setReason(e.target.value)} />
                </label>
                <button className="btn btn--secondary" disabled={busy || reason.trim().length < 10}>Return to preparer</button>
              </form>
            </div>
          )}
          {manager && ["APPROVED", "SUBMITTED"].includes(report.status) && (
            <form className="card" onSubmit={(event) => { event.preventDefault(); change(report.status === "APPROVED" ? "submit" : "acknowledge", { reference: reference.trim() }); }}>
              <p>Submission and acknowledgement are simulated; no report is sent to a regulator.</p>
              <label className="field" htmlFor="report-reference">{report.status === "APPROVED" ? "Submission" : "Acknowledgement"} reference
                <input id="report-reference" className="input" maxLength={120} required value={reference} onChange={(e) => setReference(e.target.value)} />
              </label>
              <button className="btn btn--primary" disabled={busy || !reference.trim()}>{report.status === "APPROVED" ? "Record submission" : "Record acknowledgement"}</button>
            </form>
          )}
          {hasAnyRole(ROLE_GROUPS.REVIEWERS) && report.status === "ACKNOWLEDGED" && <button className="btn btn--secondary" disabled={busy} onClick={() => change("amend")}>Create amendment</button>}
          <div className="card">
            <h2>History</h2>
            {report.history.length === 0 ? <p>No history available.</p> : (
              <ol>{report.history.map((item, index) => (
                <li key={`${item.occurredAt}-${index}`}>{formatDateTime(item.occurredAt)} — {item.action.replaceAll("_", " ")} by {item.actorName || item.actorId}{item.reason && `: ${item.reason}`}</li>
              ))}</ol>
            )}
          </div>
        </>
      )}
    </section>
  );
}

function EditForm({ report, busy, onSave }) {
  const [title, setTitle] = useState(report.title);
  const [narrative, setNarrative] = useState(report.narrative);
  return (
    <form className="card" onSubmit={(event) => { event.preventDefault(); onSave({ title: title.trim(), narrative: narrative.trim() }); }}>
      <h2>Edit draft</h2>
      <label className="field" htmlFor="edit-title">Title
        <input id="edit-title" className="input" maxLength={200} required value={title} onChange={(e) => setTitle(e.target.value)} />
      </label>
      <label className="field" htmlFor="edit-narrative">Narrative (at least 20 characters to validate)
        <textarea id="edit-narrative" className="input" maxLength={4000} required rows={7} value={narrative} onChange={(e) => setNarrative(e.target.value)} />
      </label>
      <button className="btn btn--secondary" disabled={busy || !title.trim() || !narrative.trim()}>Save changes</button>
    </form>
  );
}
