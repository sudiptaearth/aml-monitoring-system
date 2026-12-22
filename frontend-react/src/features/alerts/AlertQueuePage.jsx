import { useNavigate, useSearchParams } from "react-router-dom";
import { PageHeader } from "../../components/common/PageHeader";
import { DataTable } from "../../components/common/DataTable";
import { FilterPanel } from "../../components/common/FilterPanel";
import { StatusBadge, getStatusMeta } from "../../components/common/StatusBadge";
import { usePagedQuery } from "../../hooks/usePagedQuery";
import { alertService } from "../../services/alertService";
import { formatDateTime } from "../../utils/format";
import { filtersFromUrl } from "../../utils/urlFilters";
import { SCREENS } from "../../config/screens";

// Screen 5 (§12), wired to GET /alerts with server paging, sorting and filters.
// A link can preset filters, e.g. /alerts?status=OPEN&severity=HIGH.

const FILTERS = [
  {
    name: "severity",
    label: "Severity",
    type: "select",
    options: ["CRITICAL", "HIGH", "MEDIUM", "INFORMATIONAL"].map((v) => ({ value: v, label: v.charAt(0) + v.slice(1).toLowerCase() })),
  },
  {
    name: "status",
    label: "Status",
    type: "select",
    options: [
      { value: "OPEN", label: "All open" },
      ...["NEW", "IN_REVIEW", "LINKED_TO_CASE", "CLOSED_FALSE_POSITIVE", "CLOSED_NO_CONCERN", "CLOSED_WITH_CASE"].map((s) => ({
        value: s,
        label: getStatusMeta("alert", s).label,
      })),
    ],
  },
  {
    name: "assignee",
    label: "Owner",
    type: "select",
    options: [
      { value: "me", label: "Me" },
      { value: "unassigned", label: "Unassigned" },
    ],
  },
  { name: "ruleCode", label: "Rule", type: "text", placeholder: "TM-002" },
  { name: "customerId", label: "Customer", type: "text", placeholder: "CUS-10025" },
  { name: "created", label: "Created", type: "dateRange" },
];

// List view shows identifiers only, no customer names (§17 UI standards).
const COLUMNS = [
  { key: "alertId", header: "Alert", sortable: true, render: (r) => <span className="nowrap">{r.alertId}</span> },
  { key: "severity", header: "Severity", sortable: true, render: (r) => <StatusBadge domain="severity" status={r.severity} /> },
  { key: "ruleCode", header: "Rule", render: (r) => `${r.ruleCode} v${r.ruleVersion} · ${r.ruleName}` },
  { key: "customerId", header: "Customer ID", sortable: true },
  { key: "matchCount", header: "Matches", align: "right" },
  { key: "lastActivityAt", header: "Last activity", sortable: true, render: (r) => formatDateTime(r.lastActivityAt) },
  { key: "status", header: "Status", render: (r) => <StatusBadge domain="alert" status={r.status} /> },
  { key: "assignee", header: "Owner", render: (r) => r.assigneeName ?? r.assignee ?? "Unassigned" },
  { key: "createdAt", header: "Created", sortable: true, render: (r) => formatDateTime(r.createdAt) },
];

export function AlertQueuePage() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const query = usePagedQuery((params) => alertService.getAlerts(params), {
    initialSort: { field: "severity", direction: "desc" },
    initialFilters: filtersFromUrl(searchParams, ["severity", "status", "assignee", "ruleCode", "customerId"]),
  });

  return (
    <section className="page" aria-labelledby="page-title">
      <PageHeader title={SCREENS.alertQueue.title} subtitle={SCREENS.alertQueue.purpose} breadcrumbs={[{ label: "Alerts" }]} />
      <p className="notice" role="note">
        An alert is an indication for review, not proof of fraud or money laundering.
      </p>
      <FilterPanel fields={FILTERS} values={query.filters} onApply={query.setFilters} />
      <DataTable
        caption="Alert queue"
        columns={COLUMNS}
        rows={query.rows}
        rowKey={(r) => r.alertId}
        loading={query.loading}
        error={query.error}
        onRetry={query.reload}
        page={query.page}
        size={query.size}
        totalElements={query.totalElements}
        onPageChange={query.setPage}
        onSizeChange={query.setSize}
        sort={query.sort}
        onSortChange={query.setSort}
        onRowClick={(r) => navigate(`/alerts/${encodeURIComponent(r.alertId)}`)}
        emptyMessage="No alerts match these filters. If this is a fresh start, load the demo data (see RUNNING.md)."
      />
    </section>
  );
}
