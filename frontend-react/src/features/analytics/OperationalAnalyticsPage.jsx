import { PageHeader } from "../../components/common/PageHeader";
import { ErrorState, LoadingState } from "../../components/common/StateViews";
import { useApiQuery } from "../../hooks/useApiQuery";
import { dashboardService } from "../../services/dashboardService";

function value(number) {
  return typeof number === "number" ? number.toLocaleString() : "Unavailable";
}

export function OperationalAnalyticsPage() {
  const query = useApiQuery(dashboardService.getSummary);
  const alertTrends = useApiQuery(dashboardService.getAlertAnalytics);
  const caseTrends = useApiQuery(dashboardService.getCaseAnalytics);
  const { alerts, cases, transactions, unavailableSections = [] } = query.data ?? {};
  return (
    <section className="page" aria-labelledby="page-title">
      <PageHeader title="Operational analytics" subtitle="Current authorized operational counts." />
      <p>Daily figures cover the last 30 UTC dates, including today. Closure counts include repeat closures after reopening.</p>
      {query.loading && <LoadingState label="Loading operational counts…" />}
      {query.error && <ErrorState title="Unable to load operational counts" error={query.error} onRetry={query.reload} />}
      {unavailableSections.length > 0 && <ErrorState title="Some counts are unavailable" error={{ message: unavailableSections.join(", ") }} onRetry={query.reload} />}
      {query.data && (
        <div className="dashboard__columns">
          <section className="card">
            <h2 className="h3">Alerts</h2>
            <dl className="meta-grid">
              <dt>Total</dt><dd>{value(alerts?.total)}</dd>
              <dt>Open</dt><dd>{value(alerts?.open)}</dd>
              <dt>Unassigned</dt><dd>{value(alerts?.unassigned)}</dd>
              <dt>Linked to cases</dt><dd>{value(alerts?.linkedToCase)}</dd>
              <dt>Closed</dt><dd>{value(alerts?.closed)}</dd>
            </dl>
          </section>
          <section className="card">
            <h2 className="h3">Cases</h2>
            <dl className="meta-grid">
              <dt>Open</dt><dd>{value(cases?.open)}</dd>
              <dt>Unassigned</dt><dd>{value(cases?.unassigned)}</dd>
              <dt>Pending approval</dt><dd>{value(cases?.pendingApproval)}</dd>
              <dt>Closed</dt><dd>{value(cases?.closed)}</dd>
            </dl>
          </section>
          <section className="card">
            <h2 className="h3">Transactions</h2>
            <dl className="meta-grid">
              <dt>Total</dt><dd>{value(transactions?.total)}</dd>
              <dt>Monitored</dt><dd>{value(transactions?.monitored)}</dd>
              <dt>Matched a rule</dt><dd>{value(transactions?.matched)}</dd>
              <dt>Waiting</dt><dd>{value(transactions?.waiting)}</dd>
              <dt>Quarantined</dt><dd>{value(transactions?.quarantined)}</dd>
            </dl>
          </section>
        </div>
      )}
      <section className="card">
        <h2 className="h3">Alert volume by day</h2>
        {alertTrends.loading && <LoadingState label="Loading alert trends…" />}
        {alertTrends.error && <ErrorState title="Alert trends unavailable" error={alertTrends.error} onRetry={alertTrends.reload} />}
        {alertTrends.data && <table className="table"><caption>Alerts created per UTC day</caption>
          <thead><tr><th>Date</th><th>Alerts created</th></tr></thead>
          <tbody>{alertTrends.data.daily.map((day) => <tr key={day.date}><td>{day.date}</td><td>{value(day.created)}</td></tr>)}</tbody>
        </table>}
      </section>
      <section className="card">
        <h2 className="h3">Case ageing and throughput</h2>
        {caseTrends.loading && <LoadingState label="Loading case analytics…" />}
        {caseTrends.error && <ErrorState title="Case analytics unavailable" error={caseTrends.error} onRetry={caseTrends.reload} />}
        {caseTrends.data && <>
          <p>Open cases grouped by time since creation, as of {caseTrends.data.asOf}.</p>
          <dl className="meta-grid">
            <dt>Under 7 days</dt><dd>{value(caseTrends.data.ageing.under7Days)}</dd>
            <dt>7 to under 30 days</dt><dd>{value(caseTrends.data.ageing.days7To30)}</dd>
            <dt>30 to under 90 days</dt><dd>{value(caseTrends.data.ageing.days30To90)}</dd>
            <dt>90 days or more</dt><dd>{value(caseTrends.data.ageing.days90AndOver)}</dd>
          </dl>
          <table className="table"><caption>Cases opened and closure events per UTC day</caption>
            <thead><tr><th>Date</th><th>Opened</th><th>Closure events</th></tr></thead>
            <tbody>{caseTrends.data.daily.map((day) => <tr key={day.date}><td>{day.date}</td><td>{value(day.opened)}</td><td>{value(day.closures)}</td></tr>)}</tbody>
          </table>
        </>}
      </section>
    </section>
  );
}
