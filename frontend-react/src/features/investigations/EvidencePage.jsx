import { Link, useParams } from "react-router-dom";
import { PageHeader } from "../../components/common/PageHeader";
import { EmptyState, ErrorState, LoadingState } from "../../components/common/StateViews";
import { StatusBadge } from "../../components/common/StatusBadge";
import { SCREENS } from "../../config/screens";
import { useApiQuery } from "../../hooks/useApiQuery";
import { alertService } from "../../services/alertService";
import { caseService } from "../../services/caseService";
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

/** Screen 11 (§12): what the case rests on. Uploading documents is not built yet, so the page doesn't offer it. */
export function EvidencePage() {
  const { caseId } = useParams();
  const { data, loading, error, reload } = useApiQuery(() => caseService.getCase(caseId), [caseId]);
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
      {data?.alerts.length === 0 && <EmptyState title="No alert is linked to this case." />}
      {data?.alerts.map((a) => (
        <LinkedAlert key={a.id} alertId={a.alertId} />
      ))}
    </section>
  );
}
