import { Link } from "react-router-dom";
import { DataTable } from "../../components/common/DataTable";
import { PageHeader } from "../../components/common/PageHeader";
import { ROLE_GROUPS } from "../../config/roles";
import { usePagedQuery } from "../../hooks/usePagedQuery";
import { reportService } from "../../services/reportService";
import { formatDateTime } from "../../utils/format";

const COLUMNS = [
  { key: "reportId", header: "Report", render: (r) => <Link to={`/reports/${encodeURIComponent(r.reportId)}`}>{r.reportId}</Link> },
  { key: "title", header: "Title" },
  { key: "type", header: "Type", render: (r) => r.type.replaceAll("_", " ") },
  { key: "caseId", header: "Case" },
  { key: "status", header: "Status", render: (r) => r.status.replaceAll("_", " ") },
  { key: "updatedAt", header: "Updated", render: (r) => formatDateTime(r.updatedAt) },
];

export function ReportListPage() {
  const query = usePagedQuery(reportService.list);
  return (
    <section className="page" aria-labelledby="page-title">
      <PageHeader title="Compliance Reports" subtitle="Review and track simulated reporting."
        actions={[{ label: "Prepare report", to: "/reports/new", roles: ROLE_GROUPS.REVIEWERS }]} />
      <DataTable caption="Compliance reports" columns={COLUMNS} rows={query.rows} rowKey={(r) => r.reportId}
        loading={query.loading} error={query.error} onRetry={query.reload} page={query.page} size={query.size}
        totalElements={query.totalElements} onPageChange={query.setPage} onSizeChange={query.setSize}
        emptyMessage="No reports are available." />
    </section>
  );
}
