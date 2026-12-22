import { DataTable } from "../../components/common/DataTable";
import { PageHeader } from "../../components/common/PageHeader";
import { RiskBadge } from "../../components/common/RiskBadge";
import { ErrorState, LoadingState } from "../../components/common/StateViews";
import { useApiQuery } from "../../hooks/useApiQuery";
import { customerRiskService } from "../../services/customerRiskService";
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
  const { data: profile, loading, error, reload } = useApiQuery(
    () => customerRiskService.getRiskProfile(customerId),
    [customerId],
  );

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
