import { useState } from "react";
import { Link } from "react-router-dom";
import { DataTable } from "../../components/common/DataTable";
import { PageHeader } from "../../components/common/PageHeader";
import { ErrorState } from "../../components/common/StateViews";
import { usePagedQuery } from "../../hooks/usePagedQuery";
import { notificationService } from "../../services/notificationService";
import { caseService } from "../../services/caseService";
import { toApiError } from "../../utils/errors";
import { formatDateTime } from "../../utils/format";

export function NotificationsPage() {
  const query = usePagedQuery(notificationService.list);
  const reminders = usePagedQuery(caseService.getTaskReminders);
  const [busy, setBusy] = useState(null);
  const [error, setError] = useState(null);

  async function markRead(id) {
    setBusy(id);
    setError(null);
    try {
      await notificationService.markRead(id);
      await query.reload();
    } catch (err) {
      setError(toApiError(err));
    } finally {
      setBusy(null);
    }
  }

  const columns = [
    { key: "caseId", header: "Assignment", render: (n) => <Link to={`/investigations/${encodeURIComponent(n.caseId)}`}>Case {n.caseId} assigned to you</Link> },
    { key: "createdAt", header: "Received", render: (n) => formatDateTime(n.createdAt) },
    { key: "readAt", header: "Status", render: (n) => n.readAt ? "Read" : "Unread" },
    { key: "action", header: "Action", render: (n) => n.readAt ? "—" : <button className="btn btn--secondary btn--sm" disabled={busy !== null} onClick={() => markRead(n.id)}>Mark as read</button> },
  ];

  return (
    <section className="page" aria-labelledby="page-title">
      <PageHeader title="Notifications" subtitle="Case assignments and due tasks." />
      <DataTable caption="Due task reminders" columns={[
        { key: "title", header: "Task", render: (task) => <Link to={`/investigations/${encodeURIComponent(task.caseId)}`}>{task.title}</Link> },
        { key: "caseId", header: "Case" },
        { key: "dueAt", header: "Due", render: (task) => formatDateTime(task.dueAt) },
      ]} rows={reminders.rows} rowKey={(task) => task.id} loading={reminders.loading} error={reminders.error}
        onRetry={reminders.reload} page={reminders.page} size={reminders.size} totalElements={reminders.totalElements}
        onPageChange={reminders.setPage} onSizeChange={reminders.setSize} emptyMessage="No tasks are due." />
      {error && <ErrorState title="Unable to update notification" error={error} />}
      <DataTable caption="Case assignment notifications" columns={columns} rows={query.rows} rowKey={(n) => n.id}
        loading={query.loading} error={query.error} onRetry={query.reload} page={query.page} size={query.size}
        totalElements={query.totalElements} onPageChange={query.setPage} onSizeChange={query.setSize}
        emptyMessage="No case assignment notifications." />
    </section>
  );
}
