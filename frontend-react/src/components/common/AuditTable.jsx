import { useState } from "react";
import { DataTable } from "./DataTable";
import { FilterPanel } from "./FilterPanel";
import { Modal } from "./Modal";
import { formatDateTime } from "../../utils/format";

const FILTER_FIELDS = [
  { name: "actorId", label: "Actor", type: "text", placeholder: "USR-104" },
  { name: "action", label: "Action", type: "text", placeholder: "ALERT_ASSIGNED" },
  { name: "entityId", label: "Entity", type: "text", placeholder: "CASE-2026-00142" },
  { name: "correlationId", label: "Correlation ID", type: "text" },
  {
    name: "outcome",
    label: "Outcome",
    type: "select",
    options: [
      { value: "SUCCESS", label: "Success" },
      { value: "DENIED", label: "Denied" },
      { value: "FAILURE", label: "Failure" },
    ],
  },
  { name: "timestamp", label: "Date", type: "dateRange" },
];

/**
 * Searchable, server-paginated audit events (§10, §12). Read-only: there are no
 * edit or delete actions. Event details open only when `canViewDetails` is
 * true, because before/after values may hold protected data.
 *
 * Pass the paging props from usePagedQuery(auditService.search).
 */
export function AuditTable({ query, canViewDetails = false }) {
  const [selected, setSelected] = useState(null);

  const columns = [
    { key: "timestamp", header: "Time (local)", sortable: true, render: (r) => formatDateTime(r.timestamp) },
    { key: "actorId", header: "Actor", sortable: true },
    { key: "action", header: "Action", sortable: true },
    { key: "entity", header: "Target", render: (r) => `${r.entityType ?? ""} ${r.entityId ?? ""}`.trim() || "—" },
    { key: "outcome", header: "Outcome", render: (r) => <span className={`outcome outcome--${r.outcome}`}>{r.outcome}</span> },
    { key: "correlationId", header: "Correlation", render: (r) => <code>{r.correlationId ?? "—"}</code> },
  ];

  return (
    <div className="audit-table">
      <FilterPanel fields={FILTER_FIELDS} values={query.filters} onApply={query.setFilters} />
      <DataTable
        caption="Audit events"
        columns={columns}
        rows={query.rows}
        rowKey={(r) => r.auditEventId}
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
        onRowClick={canViewDetails ? setSelected : undefined}
        emptyMessage="No audit events match these filters."
      />
      <Modal
        open={!!selected}
        title={`Audit event ${selected?.auditEventId ?? ""}`}
        onClose={() => setSelected(null)}
        footer={
          <button type="button" className="btn btn--secondary" onClick={() => setSelected(null)} data-autofocus>
            Close
          </button>
        }
      >
        {selected && (
          <dl className="meta-grid">
            <dt>Actor</dt>
            <dd>
              {selected.actorId} {selected.actorRole && `(${selected.actorRole})`}
            </dd>
            <dt>Action</dt>
            <dd>{selected.action}</dd>
            <dt>Target</dt>
            <dd>
              {selected.entityType} {selected.entityId}
            </dd>
            <dt>Time</dt>
            <dd>{formatDateTime(selected.timestamp)}</dd>
            <dt>Outcome</dt>
            <dd>{selected.outcome}</dd>
            <dt>Reason code</dt>
            <dd>{selected.reasonCode ?? "—"}</dd>
            <dt>Correlation ID</dt>
            <dd>
              <code>{selected.correlationId ?? "—"}</code>
            </dd>
          </dl>
        )}
      </Modal>
    </div>
  );
}
