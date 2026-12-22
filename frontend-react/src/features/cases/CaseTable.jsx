import { useNavigate } from "react-router-dom";
import { DataTable } from "../../components/common/DataTable";
import { StatusBadge } from "../../components/common/StatusBadge";
import { formatDateTime } from "../../utils/format";

const COLUMNS = [
  { key: "caseId", header: "Case", sortable: true },
  { key: "title", header: "Title" },
  { key: "status", header: "Status", render: (c) => <StatusBadge domain="case" status={c.status} /> },
  { key: "priority", header: "Priority", render: (c) => <StatusBadge domain="severity" status={c.priority} /> },
  { key: "ownerName", header: "Owner", sortable: true, render: (c) => c.ownerName ?? "Unassigned" },
  { key: "createdAt", header: "Opened", sortable: true, render: (c) => formatDateTime(c.createdAt) },
  { key: "updatedAt", header: "Last change", sortable: true, render: (c) => formatDateTime(c.updatedAt) },
];

/** Cases as a paged table; a row opens the investigation workspace. `query` comes from usePagedQuery. */
export function CaseTable({ query, caption, emptyMessage }) {
  const navigate = useNavigate();
  return (
    <DataTable
      caption={caption}
      columns={COLUMNS}
      rows={query.rows}
      rowKey={(c) => c.caseId}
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
      onRowClick={(c) => navigate(`/investigations/${encodeURIComponent(c.caseId)}`)}
      emptyMessage={emptyMessage}
    />
  );
}
