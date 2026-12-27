import { DataTable } from "../../components/common/DataTable";
import { PageHeader } from "../../components/common/PageHeader";
import { RiskBadge } from "../../components/common/RiskBadge";
import { ErrorState, LoadingState, SuccessNotice } from "../../components/common/StateViews";
import { ROLES } from "../../config/roles";
import { useApiQuery } from "../../hooks/useApiQuery";
import { useAuth } from "../../hooks/useAuth";
import { customerRiskService } from "../../services/customerRiskService";
import { toApiError } from "../../utils/errors";
import { formatDateTime } from "../../utils/format";
import { DILIGENCE_LABELS, DIMENSION_LABELS, REVIEW_LABELS, TYPE_LABELS, formatDate } from "./labels";

const FACTOR_COLUMNS = [
  { key: "dimension", header: "Factor", render: (f) => DIMENSION_LABELS[f.dimension] ?? f.dimension },
  {
    key: "explanation",
    header: "Why",
    render: (f) => (
      <>
        {f.explanation}
        {f.reasonCode && (
          <>
            {" "}
            <code>{f.reasonCode}</code>
          </>
        )}
      </>
    ),
  },
  { key: "rating", header: "Rating (0–100)", align: "right" },
  { key: "weight", header: "Weight", align: "right", render: (f) => `${Math.round(f.weight * 100)}%` },
  { key: "contribution", header: "Points", align: "right", render: (f) => Number(f.contribution).toFixed(2) },
];

const HISTORY_COLUMNS = [
  { key: "assessedAt", header: "Assessed (local)", render: (h) => formatDateTime(h.assessedAt) },
  { key: "riskScore", header: "Risk", render: (h) => <RiskBadge band={h.riskBand} score={h.riskScore} /> },
  { key: "rationale", header: "Reason" },
  { key: "assessedBy", header: "By" },
  { key: "methodologyVersion", header: "Methodology", render: (h) => <code>{h.methodologyVersion}</code> },
];

export function RiskProfileDetail({ customerId }) {
  const { data, loading, error, reload } = useApiQuery(
    () => customerRiskService.getRiskProfile(customerId),
    [customerId],
  );
  const { hasAnyRole } = useAuth();
  const [updated, setUpdated] = useState(null);
  const profile = updated ?? data;

  return (
    <section className="page" aria-labelledby="page-title">
      <PageHeader
        title={profile?.displayName ?? customerId}
        subtitle={profile ? `${customerId} · ${TYPE_LABELS[profile.customerType]} · ${profile.sector}` : undefined}
        breadcrumbs={[{ label: "Risk Profiles", to: "/risk-profiles" }, { label: customerId }]}
      />
      {loading && <LoadingState label="Loading risk profile…" />}
      {!loading && error && <ErrorState error={error} title="Unable to load this risk profile" onRetry={reload} />}
      {!loading && profile && (
        <>
          {hasAnyRole([ROLES.AML_ANALYST, ROLES.SENIOR_INVESTIGATOR, ROLES.COMPLIANCE_MANAGER]) && (
            <RiskWork customerId={customerId} onAssessment={setUpdated} />
          )}
          <div className="card">
            <h2 className="h3">Current rating</h2>
            <dl className="meta-grid">
              <dt>Risk</dt>
              <dd>
                <RiskBadge band={profile.riskBand} score={profile.riskScore} methodologyVersion={profile.methodologyVersion} />
              </dd>
              <dt>Review status</dt>
              <dd>{REVIEW_LABELS[profile.reviewStatus]}</dd>
              <dt>Methodology</dt>
              <dd>
                <code>{profile.methodologyVersion}</code>
              </dd>
              <dt>Assessed</dt>
              <dd>{formatDateTime(profile.assessedAt)}</dd>
              <dt>Due diligence</dt>
              <dd>{DILIGENCE_LABELS[profile.dueDiligenceStatus]}</dd>
              <dt>Last reviewed</dt>
              <dd>{formatDateTime(profile.lastReviewedAt)}</dd>
              <dt>Next review due</dt>
              <dd>{formatDate(profile.nextReviewDueOn)}</dd>
              <dt>Customer since</dt>
              <dd>{formatDate(profile.onboardedOn)}</dd>
            </dl>
          </div>
          <div>
            <h2 className="h3">What makes up the score</h2>
            <p className="muted">Points are rating × weight. They add up to {profile.riskScore} after rounding.</p>
            <DataTable
              caption="Risk factors"
              columns={FACTOR_COLUMNS}
              rows={profile.factors}
              rowKey={(f) => f.dimension}
            />
          </div>
          <div>
            <h2 className="h3">Assessment history</h2>
            <DataTable
              caption="Assessment history"
              columns={HISTORY_COLUMNS}
              rows={profile.history}
              rowKey={(h) => h.assessmentId}
            />
          </div>
        </>
      )}
    </section>
  );
}

function RiskWork({ customerId, onAssessment }) {
  const options = useApiQuery(customerRiskService.getRiskFactors);
  const [factors, setFactors] = useState({});
  const [rationale, setRationale] = useState("");
  const [reason, setReason] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [notice, setNotice] = useState("");
  const dimensions = [...new Set((options.data ?? []).map((item) => item.dimension))];

  async function submit(event, action) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    setNotice("");
    try {
      if (action === "review") {
        await customerRiskService.startReview(customerId, { reason: reason.trim() });
        setReason("");
        setNotice("Review started. It is not yet completed.");
      } else {
        const { data } = await customerRiskService.recordAssessment(customerId, {
          factors: Object.values(factors).filter(Boolean),
          rationale: rationale.trim(),
        });
        onAssessment(data);
        setNotice("Assessment recorded using the current risk methodology.");
      }
    } catch (err) {
      setError(toApiError(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="card">
      <h2 className="h3">Risk review and assessment</h2>
      {notice && <SuccessNotice>{notice}</SuccessNotice>}
      {error && <ErrorState title="Unable to save risk work" error={error} />}
      <details>
        <summary>Start a review</summary>
        <form onSubmit={(event) => submit(event, "review")}>
          <label className="field" htmlFor="review-reason">Reason for review
            <input id="review-reason" className="input" required maxLength={500} value={reason} onChange={(e) => setReason(e.target.value)} />
          </label>
          <button className="btn btn--secondary" disabled={busy || !reason.trim()}>Start review</button>
        </form>
      </details>
      <details>
        <summary>Record an assessment</summary>
        <p>Choose the observed factors. Missing dimensions are rated 60 and require review; the server calculates the score.</p>
        {options.loading && <LoadingState label="Loading available factors…" />}
        {options.error && <ErrorState title="Unable to load risk factors" error={options.error} onRetry={options.reload} />}
        {options.data && (
          <form onSubmit={(event) => submit(event, "assessment")}>
            {dimensions.map((dimension) => (
              <label className="field" key={dimension} htmlFor={`factor-${dimension}`}>{DIMENSION_LABELS[dimension] ?? dimension}
                <select id={`factor-${dimension}`} className="input" value={factors[dimension] ?? ""}
                  onChange={(e) => setFactors((current) => ({ ...current, [dimension]: e.target.value }))}>
                  <option value="">Missing information</option>
                  {options.data.filter((option) => option.dimension === dimension).map((option) => (
                    <option key={option.code} value={option.code}>{option.explanation} ({option.rating})</option>
                  ))}
                </select>
              </label>
            ))}
            <label className="field" htmlFor="assessment-rationale">Assessment rationale
              <textarea id="assessment-rationale" className="input" required maxLength={500} value={rationale} onChange={(e) => setRationale(e.target.value)} />
            </label>
            <button className="btn btn--primary" disabled={busy || !rationale.trim()}>Calculate and record score</button>
          </form>
        )}
      </details>
    </div>
  );
}
import { useState } from "react";
