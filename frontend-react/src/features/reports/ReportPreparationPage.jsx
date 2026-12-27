import { useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { PageHeader } from "../../components/common/PageHeader";
import { ErrorState } from "../../components/common/StateViews";
import { withIdempotencyKey } from "../../services/apiClient";
import { reportService } from "../../services/reportService";
import { toApiError } from "../../utils/errors";

const TYPES = ["INTERNAL_CASE_SUMMARY", "MONITORING", "RISK_REVIEW", "AGEING", "RULE_PERFORMANCE", "AUDIT", "REGULATORY"];

export function ReportPreparationPage() {
  const navigate = useNavigate();
  const requestConfig = useRef(withIdempotencyKey());
  const [type, setType] = useState("INTERNAL_CASE_SUMMARY");
  const [caseId, setCaseId] = useState("");
  const [title, setTitle] = useState("");
  const [narrative, setNarrative] = useState("");
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const caseRequired = type === "INTERNAL_CASE_SUMMARY" || type === "REGULATORY";

  async function submit(event) {
    event.preventDefault();
    setError(null);
    setBusy(true);
    try {
      const { data } = await reportService.create(
        { type, caseId: caseId.trim() || null, title: title.trim(), narrative: narrative.trim() },
        requestConfig.current,
      );
      navigate(`/reports/${encodeURIComponent(data.reportId)}`);
    } catch (err) {
      setError(toApiError(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="page" aria-labelledby="page-title">
      <PageHeader title="Prepare report" breadcrumbs={[{ label: "Reports", to: "/reports" }, { label: "New report" }]} />
      <form className="card" onSubmit={submit}>
        <div className="field">
          <label className="field__label" htmlFor="report-type">Report type</label>
          <select className="input" id="report-type" value={type} onChange={(e) => setType(e.target.value)}>
            {TYPES.map((t) => <option key={t} value={t}>{t.replaceAll("_", " ")}</option>)}
          </select>
        </div>
        <div className="field">
          <label className="field__label" htmlFor="report-case">Closed case ID {caseRequired ? "(required)" : "(optional)"}</label>
          <input className="input" id="report-case" value={caseId} maxLength={40} required={caseRequired}
            onChange={(e) => setCaseId(e.target.value)} />
        </div>
        <div className="field">
          <label className="field__label" htmlFor="report-title">Title</label>
          <input className="input" id="report-title" required maxLength={200} value={title} onChange={(e) => setTitle(e.target.value)} />
        </div>
        <div className="field">
          <label className="field__label" htmlFor="report-narrative">Narrative</label>
          <textarea className="input" id="report-narrative" required maxLength={4000} rows={7}
            value={narrative} onChange={(e) => setNarrative(e.target.value)} />
        </div>
        {error && <ErrorState title="Unable to create report" error={error} />}
        <button type="submit" className="btn btn--primary" disabled={busy}>{busy ? "Creating…" : "Create draft"}</button>
      </form>
    </section>
  );
}
