import { Link } from "react-router-dom";
import { PageHeader } from "../../components/common/PageHeader";
import { EmptyState, ErrorState, LoadingState } from "../../components/common/StateViews";
import { StatusBadge } from "../../components/common/StatusBadge";
import { ROLE_GROUPS, ROLES } from "../../config/roles";
import { SCREENS } from "../../config/screens";
import { useApiQuery } from "../../hooks/useApiQuery";
import { useAuth } from "../../hooks/useAuth";
import { alertService } from "../../services/alertService";
import { caseService } from "../../services/caseService";
import { transactionService } from "../../services/transactionService";

const SEVERITIES = ["CRITICAL", "HIGH", "MEDIUM", "INFORMATIONAL"];
const QUEUE_SIZE = 5;

function count(value) {
  return typeof value === "number" ? value.toLocaleString() : "—";
}

/** One headline number. It links to the list behind it only when the user may open that list. */
function KpiCard({ label, value, hint, to }) {
  const body = (
    <>
      <span className="kpi__label">{label}</span>
      <span className="kpi__value">{count(value)}</span>
      {hint && <span className="kpi__hint">{hint}</span>}
    </>
  );
  return to ? (
    <Link to={to} className="kpi card">
      {body}
    </Link>
  ) : (
    <div className="kpi card">{body}</div>
  );
}

function OpenBySeverity({ counts, linked }) {
  const max = Math.max(1, ...SEVERITIES.map((s) => counts[s] ?? 0));
  return (
    <ul className="bar-list">
      {SEVERITIES.map((severity) => {
        const value = counts[severity] ?? 0;
        const row = (
          <>
            <StatusBadge domain="severity" status={severity} />
            <span className="bar-list__track" aria-hidden="true">
              <span className="bar-list__fill" style={{ width: `${(value / max) * 100}%` }} />
            </span>
            <span className="bar-list__value">{count(value)}</span>
          </>
        );
        return (
          <li key={severity}>
            {linked ? (
              <Link className="bar-list__row" to={`/alerts?status=OPEN&severity=${severity}`}>
                {row}
              </Link>
            ) : (
              <span className="bar-list__row">{row}</span>
            )}
          </li>
        );
      })}
    </ul>
  );
}

function WorkList({ title, query, emptyMessage, item }) {
  const rows = query.data?.content ?? [];
  return (
    <section className="card" aria-label={title}>
      <h2 className="h3">{title}</h2>
      {query.loading && <LoadingState />}
      {query.error && <ErrorState error={query.error} title="Unable to load this list" onRetry={query.reload} />}
      {query.data && rows.length === 0 && <EmptyState title={emptyMessage} />}
      {rows.length > 0 && (
        <ul className="priority-queue">
          {rows.map((row) => {
            const { id, to, text, badge } = item(row);
            return (
              <li key={id} className="priority-queue__item">
                <Link to={to}>{id}</Link>
                <span className="priority-queue__title">{text}</span>
                {badge}
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}

function alertItem(a) {
  return {
    id: a.alertId,
    to: `/alerts/${encodeURIComponent(a.alertId)}`,
    text: `${a.ruleName} · ${a.customerId}`,
    badge: <StatusBadge domain="severity" status={a.severity} />,
  };
}

function caseItem(c) {
  return {
    id: c.caseId,
    to: `/investigations/${encodeURIComponent(c.caseId)}`,
    text: c.title,
    badge: <StatusBadge domain="case" status={c.status} />,
  };
}

/**
 * Screen 2 (§11, §12). Each service reports its own counts, so when one is down
 * the rest of the page still works.
 */
export function DashboardPage() {
  const { hasAnyRole } = useAuth();
  const readsAlerts = hasAnyRole(ROLE_GROUPS.ALERT_READERS);
  const worksCases = hasAnyRole(ROLE_GROUPS.INVESTIGATORS);
  const approves = hasAnyRole([ROLES.COMPLIANCE_MANAGER]);
  // Fraud analysts don't work with cases at all, so they don't see case counts either.
  const seesCases = hasAnyRole(ROLE_GROUPS.ANY.filter((r) => r !== ROLES.FRAUD_ANALYST));

  const alerts = useApiQuery(() => alertService.getSummary());
  const cases = useApiQuery(() => caseService.getSummary(), [], { enabled: seesCases });
  const transactions = useApiQuery(() => transactionService.getSummary());
  const topAlerts = useApiQuery(
    () => alertService.getAlerts({ status: "OPEN", sort: "severity,desc", page: 0, size: QUEUE_SIZE }),
    [],
    { enabled: readsAlerts },
  );
  const caseWork = useApiQuery(
    () => caseService.getCases({ ...(approves ? { status: "PENDING_APPROVAL" } : { owner: "me", open: true }), page: 0, size: QUEUE_SIZE }),
    [],
    { enabled: worksCases },
  );

  const summaries = [alerts, transactions, ...(seesCases ? [cases] : [])];
  const failed = summaries.filter((q) => q.error);
  const link = (allowed, to) => (allowed ? to : undefined);

  return (
    <section className="page" aria-labelledby="page-title">
      <PageHeader title={SCREENS.dashboard.title} subtitle={SCREENS.dashboard.purpose} />
      {summaries.some((q) => q.loading) && <LoadingState label="Loading overview…" />}
      {failed.length > 0 && (
        <ErrorState
          error={failed[0].error}
          title="Some numbers could not be loaded"
          onRetry={() => failed.forEach((q) => q.reload())}
        />
      )}
      <div className="kpi-grid">
        <KpiCard
          label="Open alerts"
          value={alerts.data?.open}
          hint={alerts.data && `${count(alerts.data.unassigned)} unassigned`}
          to={link(readsAlerts, "/alerts?status=OPEN")}
        />
        {seesCases && (
          <>
            <KpiCard
              label="Open cases"
              value={cases.data?.open}
              hint={cases.data && `${count(cases.data.unassigned)} unassigned`}
              to={link(worksCases, "/cases?status=OPEN")}
            />
            <KpiCard
              label="Cases waiting for approval"
              value={cases.data?.pendingApproval}
              to={link(worksCases, "/cases?status=PENDING_APPROVAL")}
            />
          </>
        )}
        <KpiCard
          label="Transactions"
          value={transactions.data?.total}
          hint={transactions.data && `${count(transactions.data.monitored)} checked, ${count(transactions.data.waiting)} waiting`}
          to={link(hasAnyRole(ROLE_GROUPS.ANALYSTS), "/transactions")}
        />
        <KpiCard
          label="Transactions that matched a rule"
          value={transactions.data?.matched}
          to={link(hasAnyRole(ROLE_GROUPS.ANALYSTS), "/transactions?monitoringOutcome=MATCHED")}
        />
      </div>
      <div className="dashboard__columns">
        <section className="card" aria-labelledby="severity-title">
          <h2 id="severity-title" className="h3">
            Open alerts by severity
          </h2>
          {alerts.data ? <OpenBySeverity counts={alerts.data.openBySeverity} linked={readsAlerts} /> : <p className="muted">—</p>}
        </section>
        {readsAlerts && (
          <WorkList title="Most severe open alerts" query={topAlerts} emptyMessage="No open alerts." item={alertItem} />
        )}
        {worksCases && (
          <WorkList
            title={approves ? "Cases waiting for your approval" : "Your open cases"}
            query={caseWork}
            emptyMessage={approves ? "No cases are waiting for approval." : "No cases are assigned to you."}
            item={caseItem}
          />
        )}
      </div>
    </section>
  );
}
