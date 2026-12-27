import { useId, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { AssignDialog } from "../../components/common/AssignDialog";
import { CustomerRisk } from "../../components/common/CustomerRisk";
import { PageHeader } from "../../components/common/PageHeader";
import { ErrorState, LoadingState, SuccessNotice } from "../../components/common/StateViews";
import { StatusBadge, getStatusMeta } from "../../components/common/StatusBadge";
import { Timeline } from "../../components/common/Timeline";
import { useApiQuery } from "../../hooks/useApiQuery";
import { caseService } from "../../services/caseService";
import { toApiError } from "../../utils/errors";
import { formatDateTime } from "../../utils/format";
import { ACTION_LABELS, humanize } from "../cases/caseLabels";
import { StatusChangeDialog } from "./StatusChangeDialog";

/** The case history, merged from the parts the service returns. */
function timelineEvents({ summary, alerts, assignments, statusChanges, notes }) {
  const status = (s) => getStatusMeta("case", s).label;
  return [
    // Same timestamp as the opening; listed first so it shows above it, newest first.
    ...alerts.map((a) => ({ id: `alert-${a.id}`, timestamp: a.linkedAt, type: "alert", title: `Alert ${a.alertId} linked` })),
    { id: "opened", timestamp: summary.createdAt, type: "case", title: "Case opened", actor: summary.createdByName },
    ...assignments.map((a) => ({
      id: `assignment-${a.id}`,
      timestamp: a.assignedAt,
      type: "case",
      title: `Assigned to ${a.assigneeName}`,
      actor: a.assignedByName,
    })),
    ...statusChanges.map((s) => ({
      id: `status-${s.id}`,
      timestamp: s.changedAt,
      type: "case",
      title: `${status(s.fromStatus)} → ${status(s.toStatus)}`,
      description: [s.reasonCode && humanize(s.reasonCode), s.rationale].filter(Boolean).join(": "),
      actor: s.changedByName,
    })),
    ...notes.map((n) => ({ id: `note-${n.id}`, timestamp: n.createdAt, type: "note", title: "Note added", description: n.body, actor: n.authorName })),
  ];
}

function NoteForm({ onSubmit }) {
  const id = useId();
  const [body, setBody] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  async function handleSubmit(event) {
    event.preventDefault();
    if (!body.trim()) {
      setError("Write a note first.");
      return;
    }
    setBusy(true);
    setError(null);
    try {
      await onSubmit(body.trim());
      setBody("");
    } catch (err) {
      setError(toApiError(err).message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <form onSubmit={handleSubmit} noValidate>
      <div className="field">
        <label className="field__label" htmlFor={id}>
          Add a note
        </label>
        <textarea id={id} className="input" rows={3} maxLength={4000} value={body} onChange={(e) => setBody(e.target.value)} />
        {error && (
          <span className="field__error" role="alert">
            {error}
          </span>
        )}
      </div>
      <button type="submit" className="btn btn--primary" disabled={busy}>
        {busy ? "Saving…" : "Add note"}
      </button>
    </form>
  );
}

function DecisionForm({ onSubmit }) {
  const [decision, setDecision] = useState("NO_FILING");
  const [rationale, setRationale] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  async function handleSubmit(event) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await onSubmit({ decision, rationale: rationale.trim() });
      setRationale("");
    } catch (err) {
      setError(toApiError(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <form className="card" onSubmit={handleSubmit}>
      <h2 className="h3">Record independent decision</h2>
      <p>Recording a decision does not close the case or submit a report.</p>
      <label className="field" htmlFor="case-decision">Decision
        <select id="case-decision" className="input" value={decision} onChange={(e) => setDecision(e.target.value)}>
          <option value="NO_FILING">No filing</option>
          <option value="CONTINUE_MONITORING">Continue monitoring</option>
          <option value="REPORT_REVIEW_NEEDED">Report review needed</option>
        </select>
      </label>
      <label className="field" htmlFor="decision-rationale">Rationale (at least 20 characters)
        <textarea id="decision-rationale" className="input" required maxLength={2000}
          value={rationale} onChange={(e) => setRationale(e.target.value)} />
      </label>
      {error && <ErrorState title="Unable to record decision" error={error} />}
      <button className="btn btn--primary" disabled={busy || rationale.trim().length < 20}>Record decision</button>
    </form>
  );
}

function TaskForm({ onSubmit }) {
  const [title, setTitle] = useState("");
  const [dueAt, setDueAt] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  async function submit(event) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await onSubmit({ title: title.trim(), dueAt: new Date(dueAt).toISOString() });
      setTitle("");
      setDueAt("");
    } catch (err) {
      setError(toApiError(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <form onSubmit={submit}>
      <label className="field" htmlFor="task-title">Task
        <input id="task-title" className="input" value={title} onChange={(e) => setTitle(e.target.value)} maxLength={200} required />
      </label>
      <label className="field" htmlFor="task-due">Due date and time
        <input id="task-due" className="input" type="datetime-local" value={dueAt} onChange={(e) => setDueAt(e.target.value)} required />
      </label>
      {error && <ErrorState title="Unable to create task" error={error} />}
      <button className="btn btn--secondary" disabled={busy || !title.trim() || !dueAt}>Add task</button>
    </form>
  );
}

function CaseTasks({ detail, onCreate, onComplete }) {
  const [busy, setBusy] = useState(null);
  const [error, setError] = useState(null);

  async function complete(taskId) {
    setBusy(taskId);
    setError(null);
    try {
      await onComplete(taskId);
    } catch (err) {
      setError(toApiError(err));
    } finally {
      setBusy(null);
    }
  }

  return (
    <div className="card">
      <h2 className="h3">Tasks</h2>
      <p>Open tasks belong to the current case owner. Due tasks appear in their notifications.</p>
      {detail.tasks?.length ? <ul>{detail.tasks.map((task) => (
        <li key={task.id}>
          {task.title} — due {formatDateTime(task.dueAt)} — {task.completedAt ? "Completed" : "Open"}
          {!task.completedAt && detail.canManageTasks && (
            <button type="button" className="btn btn--secondary btn--sm" disabled={busy !== null}
              onClick={() => complete(task.id)}>Complete task</button>
          )}
        </li>
      ))}</ul> : <p>No tasks yet.</p>}
      {error && <ErrorState title="Unable to complete task" error={error} />}
      {detail.canManageTasks && <TaskForm onSubmit={onCreate} />}
    </div>
  );
}

function nextStepHint(detail) {
  if (!detail.summary.ownerId) return "Assign the case to start working on it.";
  if (detail.allowedTransitions.length > 0) return null;
  if (detail.summary.status === "PENDING_APPROVAL") return "Waiting for a reviewer who did not work on this case.";
  if (detail.summary.status === "REOPENED") return "Assign the case to start working on it again.";
  return null;
}

/**
 * Screen 10 (§12): one case with its linked alerts, notes and history. The
 * service says what this user may do next (canAssign, canAddNote,
 * allowedTransitions), so no permission or state rule is repeated here.
 */
export function InvestigationWorkspacePage() {
  const { caseId } = useParams();
  // Keyed by case, so moving to another case never shows the previous one's data.
  return <CaseWorkspace key={caseId} caseId={caseId} />;
}

function CaseWorkspace({ caseId }) {
  const loaded = useApiQuery(() => caseService.getCase(caseId), [caseId]);
  const [updated, setUpdated] = useState(null); // the case as returned by the last change
  const [dialog, setDialog] = useState(null); // "assign" or an allowed transition
  const [notice, setNotice] = useState(null);

  const detail = updated ?? loaded.data;
  const breadcrumbs = [{ label: "Cases", to: "/cases" }, { label: caseId }];

  if (!detail) {
    return (
      <section className="page" aria-labelledby="page-title">
        <PageHeader title={`Case ${caseId}`} breadcrumbs={breadcrumbs} />
        {loaded.error ? (
          <ErrorState error={loaded.error} title="Unable to open this case" onRetry={loaded.reload} />
        ) : (
          <LoadingState label="Loading case…" />
        )}
      </section>
    );
  }

  const { summary } = detail;

  async function apply(request, message) {
    setNotice(null);
    try {
      const { data } = await request;
      setUpdated(data);
      setDialog(null);
      setNotice(message);
    } catch (err) {
      const apiError = toApiError(err);
      if (apiError.status === 409) {
        // Someone else changed the case: show its current state so the next attempt can succeed.
        const latest = await caseService.getCase(caseId).catch(() => null);
        if (latest) setUpdated(latest.data);
      }
      throw apiError;
    }
  }

  const hint = nextStepHint(detail);

  return (
    <section className="page" aria-labelledby="page-title">
      <PageHeader
        title={summary.title}
        subtitle={summary.caseId}
        breadcrumbs={breadcrumbs}
        actions={[
          ...(detail.canAssign
            ? [{ label: summary.ownerId ? "Reassign" : "Assign", variant: "secondary", onClick: () => setDialog("assign") }]
            : []),
          ...detail.allowedTransitions.map((t) => ({
            label: ACTION_LABELS[t.action] ?? humanize(t.action),
            variant: "secondary",
            onClick: () => setDialog(t),
          })),
        ]}
      />
      {notice && <SuccessNotice>{notice}</SuccessNotice>}
      {hint && (
        <p className="notice" role="note">
          {hint}
        </p>
      )}
      <div className="card">
        <dl className="meta-grid">
          <dt>Status</dt>
          <dd>
            <StatusBadge domain="case" status={summary.status} />
          </dd>
          <dt>Priority</dt>
          <dd>
            <StatusBadge domain="severity" status={summary.priority} />
          </dd>
          <dt>Owner</dt>
          <dd>{summary.ownerName ?? "Unassigned"}</dd>
          <dt>Customer</dt>
          <dd>
            <CustomerRisk customerId={summary.customerId} />
          </dd>
          <dt>Linked alert</dt>
          <dd>
            {detail.alerts.length === 0
              ? "—"
              : detail.alerts.map((a) => (
                  <Link key={a.id} to={`/alerts/${encodeURIComponent(a.alertId)}`}>
                    {a.alertId}
                  </Link>
                ))}
          </dd>
          <dt>Opened</dt>
          <dd>
            {formatDateTime(summary.createdAt)} by {summary.createdByName}
          </dd>
        </dl>
      </div>
      {detail.canAddNote && (
        <div className="card">
          <NoteForm onSubmit={(body) => apply(caseService.addNote(caseId, body), "Note added.")} />
        </div>
      )}
      <CaseTasks detail={detail}
        onCreate={(task) => apply(caseService.createTask(caseId, { ...task, version: summary.version }), "Task created.")}
        onComplete={(id) => apply(caseService.completeTask(caseId, id, summary.version), "Task completed.")} />
      <p><Link to={`/investigations/${encodeURIComponent(caseId)}/evidence`}>View case evidence</Link></p>
      {detail.canRecordDecision && (
        <DecisionForm onSubmit={(change) => apply(
          caseService.recordDecision(caseId, { ...change, version: summary.version }), "Decision recorded.",
        )} />
      )}
      {detail.decisions?.length > 0 && (
        <div className="card">
          <h2 className="h3">Decisions</h2>
          <ul>{detail.decisions.map((decision) => (
            <li key={decision.id}>{humanize(decision.decision)} — {decision.rationale} ({decision.decidedByName}, {formatDateTime(decision.decidedAt)})</li>
          ))}</ul>
        </div>
      )}
      <div className="card">
        <h2 className="h3">History</h2>
        <Timeline events={timelineEvents(detail)} />
      </div>
      {dialog === "assign" && (
        <AssignDialog
          title="Assign case"
          loadPeople={caseService.getAssignees}
          currentOwnerId={summary.ownerId}
          onSubmit={(assigneeId) =>
            apply(caseService.assign(caseId, { assigneeId, version: summary.version }), "Case assigned.")
          }
          onClose={() => setDialog(null)}
        />
      )}
      {dialog && dialog !== "assign" && (
        <StatusChangeDialog
          transition={dialog}
          onSubmit={(change) =>
            apply(
              caseService.changeStatus(caseId, { ...change, version: summary.version }),
              `Status changed to ${getStatusMeta("case", change.toStatus).label}.`,
            )
          }
          onClose={() => setDialog(null)}
        />
      )}
    </section>
  );
}
