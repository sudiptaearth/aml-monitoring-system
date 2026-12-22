import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import { AssignDialog } from "../../components/common/AssignDialog";
import { CustomerRisk } from "../../components/common/CustomerRisk";
import { PageHeader } from "../../components/common/PageHeader";
import { RuleParameters } from "../../components/common/RuleParameters";
import { ErrorState, LoadingState, SuccessNotice } from "../../components/common/StateViews";
import { StatusBadge } from "../../components/common/StatusBadge";
import { Timeline } from "../../components/common/Timeline";
import { ROLE_GROUPS } from "../../config/roles";
import { SCREENS } from "../../config/screens";
import { useApiQuery } from "../../hooks/useApiQuery";
import { useAuth } from "../../hooks/useAuth";
import { alertService } from "../../services/alertService";
import { toApiError } from "../../utils/errors";
import { formatDateTime } from "../../utils/format";
import { AlertTransactions } from "./AlertTransactions";
import { CloseAlertDialog } from "./CloseAlertDialog";

// Statuses in which an alert still waits for a decision, so a case can be opened from it.
const UNDECIDED = ["NEW", "IN_REVIEW", "ESCALATED"];

// The Cases page reads these and opens its New case dialog already filled in.
export function openCaseLink(alert) {
  const params = new URLSearchParams({
    fromAlert: alert.alertId,
    customerId: alert.customerId,
    priority: alert.severity,
  });
  return `/cases?${params}`;
}

const ACTION_TITLES = {
  ASSIGNED: (detail) => `Assigned to ${detail}`,
  CLOSED_FALSE_POSITIVE: () => "Closed as a false positive",
  CLOSED_NO_CONCERN: () => "Closed with no concern",
  LINKED_TO_CASE: (detail) => `Linked to case ${detail}`,
  CASE_CLOSED: (detail) => `Closed with case ${detail}`,
  CASE_REOPENED: (detail) => `Reopened with case ${detail}`,
};

function historyEvents({ alert, actions }) {
  return [
    ...actions.map((a) => ({
      id: `action-${a.id}`,
      timestamp: a.createdAt,
      type: "alert",
      title: ACTION_TITLES[a.action]?.(a.detail) ?? a.action,
      // For a closed alert the detail is the rationale; otherwise the title already holds it.
      description: a.action.startsWith("CLOSED_") ? a.detail : undefined,
      actor: a.actorName,
    })),
    { id: "raised", timestamp: alert.createdAt, type: "alert", title: `Raised by rule ${alert.ruleCode}` },
  ];
}

/** Screen 6 (§12): why the rule matched, the transactions behind it, and what was decided. */
export function AlertDetailsPage() {
  const { alertId } = useParams();
  // Keyed by alert, so moving to another alert never shows the previous one's data.
  return <AlertDetails key={alertId} alertId={alertId} />;
}

function AlertDetails({ alertId }) {
  const { hasAnyRole } = useAuth();
  const loaded = useApiQuery(() => alertService.getAlertById(alertId), [alertId]);
  const [updated, setUpdated] = useState(null); // the alert as returned by the last change
  const [dialog, setDialog] = useState(null); // "assign" or "close"
  const [notice, setNotice] = useState(null);

  const data = updated ?? loaded.data;
  const alert = data?.alert;
  const latest = data?.matches?.[0];

  async function apply(request, message) {
    setNotice(null);
    try {
      const response = await request;
      setUpdated(response.data);
      setDialog(null);
      setNotice(message);
    } catch (err) {
      const apiError = toApiError(err);
      if (apiError.status === 409) {
        // Someone else changed the alert: show its current state so the next attempt can succeed.
        const current = await alertService.getAlertById(alertId).catch(() => null);
        if (current) setUpdated(current.data);
      }
      throw apiError;
    }
  }

  const actions = !alert
    ? []
    : [
        ...(data.canAssign
          ? [{ label: alert.assignee ? "Reassign" : "Assign", variant: "secondary", onClick: () => setDialog("assign") }]
          : []),
        ...(data.canClose ? [{ label: "Close alert", variant: "secondary", onClick: () => setDialog("close") }] : []),
        ...(UNDECIDED.includes(alert.status)
          ? [{ label: "Open case", to: openCaseLink(alert), roles: ROLE_GROUPS.INVESTIGATORS }]
          : []),
      ];

  return (
    <section className="page" aria-labelledby="page-title">
      <PageHeader
        title={alert ? `${alert.alertId} · ${alert.ruleName}` : SCREENS.alertDetails.title}
        subtitle={SCREENS.alertDetails.purpose}
        breadcrumbs={[{ label: "Alerts", to: "/alerts" }, { label: alertId }]}
        actions={actions}
      />
      {notice && <SuccessNotice>{notice}</SuccessNotice>}
      <p className="notice" role="note">
        An alert is an indication for review, not proof of fraud or money laundering.
      </p>
      {!data && loaded.loading && <LoadingState />}
      {!data && loaded.error && <ErrorState error={loaded.error} onRetry={loaded.reload} />}
      {alert && latest && (
        <>
          <section className="card" aria-labelledby="why-title">
            <h2 id="why-title">Why this was flagged</h2>
            <p>{latest.explanation}</p>
            <dl className="meta-grid">
              <dt>Severity</dt>
              <dd>
                <StatusBadge domain="severity" status={alert.severity} />
              </dd>
              <dt>Status</dt>
              <dd>
                <StatusBadge domain="alert" status={alert.status} />
              </dd>
              <dt>Owner</dt>
              <dd>{alert.assigneeName ?? alert.assignee ?? "Unassigned"}</dd>
              <dt>Case</dt>
              <dd>
                {!alert.caseId && "None"}
                {alert.caseId &&
                  (hasAnyRole(ROLE_GROUPS.INVESTIGATORS) ? (
                    <Link to={`/investigations/${encodeURIComponent(alert.caseId)}`}>{alert.caseId}</Link>
                  ) : (
                    alert.caseId
                  ))}
              </dd>
              <dt>Customer</dt>
              <dd>
                <CustomerRisk customerId={alert.customerId} />
              </dd>
              <dt>Rule</dt>
              <dd>
                {alert.ruleCode} version {alert.ruleVersion}
              </dd>
              <dt>Thresholds used</dt>
              <dd>
                <RuleParameters parameters={latest.parameters} />
              </dd>
              <dt>Activity period</dt>
              <dd>
                {formatDateTime(alert.firstActivityAt)} to {formatDateTime(alert.lastActivityAt)}
              </dd>
            </dl>
          </section>
          <section className="card" aria-labelledby="txn-title">
            <h2 id="txn-title">Transactions behind this alert ({data.transactions.length})</h2>
            <AlertTransactions transactions={data.transactions} />
          </section>
          {data.matches.length > 1 && (
            <section className="card" aria-labelledby="matches-title">
              <h2 id="matches-title">Rule matches grouped here ({data.matches.length})</h2>
              <ul>
                {data.matches.map((m) => (
                  <li key={m.matchId}>
                    <code>{m.triggerTransactionId}</code>: {m.explanation}
                  </li>
                ))}
              </ul>
            </section>
          )}
          <section className="card" aria-labelledby="history-title">
            <h2 id="history-title">History</h2>
            <Timeline events={historyEvents(data)} />
          </section>
        </>
      )}
      {dialog === "assign" && (
        <AssignDialog
          title="Assign alert"
          loadPeople={alertService.getAssignees}
          currentOwnerId={alert.assignee}
          onSubmit={(assigneeId) =>
            apply(alertService.assign(alertId, { assigneeId, version: alert.version }), "Alert assigned.")
          }
          onClose={() => setDialog(null)}
        />
      )}
      {dialog === "close" && (
        <CloseAlertDialog
          onSubmit={(outcome) =>
            apply(alertService.recordDisposition(alertId, { ...outcome, version: alert.version }), "Alert closed.")
          }
          onClose={() => setDialog(null)}
        />
      )}
    </section>
  );
}
