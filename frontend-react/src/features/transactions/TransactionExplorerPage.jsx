import { useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { PageHeader } from "../../components/common/PageHeader";
import { DataTable } from "../../components/common/DataTable";
import { FilterPanel } from "../../components/common/FilterPanel";
import { Modal } from "../../components/common/Modal";
import { ErrorState, LoadingState } from "../../components/common/StateViews";
import { StatusBadge } from "../../components/common/StatusBadge";
import { useApiQuery } from "../../hooks/useApiQuery";
import { usePagedQuery } from "../../hooks/usePagedQuery";
import { transactionService } from "../../services/transactionService";
import { SCREENS } from "../../config/screens";
import { formatAmount, formatDateTime } from "../../utils/format";
import { filtersFromUrl } from "../../utils/urlFilters";

const OUTCOME_OPTIONS = [
  { value: "MATCHED", label: "Rule matched" },
  { value: "NO_MATCH", label: "Checked: no match" },
];

const FILTER_FIELDS = [
  { name: "customerId", label: "Customer", type: "text", placeholder: "CUS-10025" },
  { name: "transactionId", label: "Transaction", type: "text", placeholder: "TXN-782910" },
  { name: "date", label: "Date (UTC)", type: "dateRange" },
  { name: "amountMin", label: "Amount from", type: "text", placeholder: "0.00" },
  { name: "amountMax", label: "Amount to", type: "text", placeholder: "1000000.00" },
  {
    name: "direction",
    label: "Direction",
    type: "select",
    options: [
      { value: "INCOMING", label: "Incoming" },
      { value: "OUTGOING", label: "Outgoing" },
    ],
  },
  { name: "monitoringOutcome", label: "Monitoring", type: "select", options: OUTCOME_OPTIONS },
];

// Amounts are exact decimals on the server; the filter accepts plain numbers only.
const AMOUNT = /^\d{1,17}(\.\d{1,2})?$/;

function invalidAmount(filters) {
  return ["amountMin", "amountMax"].some((k) => filters[k] && !AMOUNT.test(String(filters[k]).trim()));
}

/** What monitoring found, or how far the transaction has got if it is not checked yet. */
function MonitoringBadge({ transaction: t }) {
  return t.monitoringOutcome ? (
    <StatusBadge domain="outcome" status={t.monitoringOutcome} />
  ) : (
    <StatusBadge domain="transaction" status={t.processingStatus} />
  );
}

function MonitoringDetails({ transactionId }) {
  const result = useApiQuery(() => transactionService.getMonitoring(transactionId), [transactionId]);
  return (
    <div>
      <h3>Monitoring result</h3>
      {result.loading && <LoadingState label="Loading monitoring result…" />}
      {result.error?.status === 404 && (
        <p>Monitoring result is not available yet. Processing is asynchronous.</p>
      )}
      {result.error && result.error.status !== 404 && <ErrorState title="Unable to load monitoring result" error={result.error} onRetry={result.reload} />}
      {result.data && (
        <>
          <p>Outcome: {OUTCOME_OPTIONS.find((option) => option.value === result.data.outcome)?.label ?? result.data.outcome}</p>
          <p>Evaluated rules: {result.data.rulesEvaluated || "None recorded"}</p>
          {result.data.warnings && <p>Warnings: {result.data.warnings}</p>}
          {result.data.matches.map((match) => (
            <div className="card" key={match.matchId}>
              <strong>{match.ruleCode} v{match.ruleVersion} — {match.ruleName}</strong>
              <p>{match.explanation}</p>
              <p>Reason: {match.reasonCode} · Severity: {match.severity}</p>
            </div>
          ))}
        </>
      )}
    </div>
  );
}

// Screen 4 (§12): search stored transactions by customer, date, amount, direction
// and monitoring result, newest first, and open one to see its details. Read-only.
export function TransactionExplorerPage() {
  const [searchParams] = useSearchParams();
  const query = usePagedQuery((params) => transactionService.search(params), {
    initialSort: { field: "transactionTimestamp", direction: "desc" },
    initialFilters: filtersFromUrl(searchParams, ["customerId", "transactionId", "direction", "monitoringOutcome"]),
  });
  const [selected, setSelected] = useState(null);
  const [filterError, setFilterError] = useState(null);

  function applyFilters(values) {
    if (invalidAmount(values)) {
      setFilterError("Amounts must be plain numbers with up to two decimals, for example 49999.50.");
      return;
    }
    setFilterError(null);
    query.setFilters(values);
  }

  const columns = [
    { key: "transactionId", header: "Transaction", render: (r) => <code>{r.transactionId}</code> },
    { key: "customerId", header: "Customer", sortable: true },
    {
      key: "transactionTimestamp",
      header: "Time (local)",
      sortable: true,
      render: (r) => formatDateTime(r.transactionTimestamp),
    },
    { key: "amount", header: "Amount", sortable: true, align: "right", render: (r) => formatAmount(r.amount, r.currency) },
    { key: "direction", header: "Direction", render: (r) => (r.direction === "INCOMING" ? "In" : "Out") },
    { key: "transactionType", header: "Type" },
    { key: "channel", header: "Channel" },
    {
      key: "processingStatus",
      header: "Monitoring",
      sortable: true,
      render: (r) => <MonitoringBadge transaction={r} />,
    },
  ];

  return (
    <section className="page" aria-labelledby="page-title">
      <PageHeader
        title={SCREENS.transactions.title}
        subtitle={SCREENS.transactions.purpose}
        breadcrumbs={[{ label: "Transactions" }]}
      />
      <FilterPanel fields={FILTER_FIELDS} values={query.filters} onApply={applyFilters} />
      {filterError && (
        <p className="field__error" role="alert">
          {filterError}
        </p>
      )}
      <DataTable
        caption="Transactions"
        columns={columns}
        rows={query.rows}
        rowKey={(r) => r.transactionId}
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
        onRowClick={setSelected}
        emptyMessage="No transactions match these filters. If this is a fresh start, load the demo data (see RUNNING.md)."
      />
      <Modal
        open={!!selected}
        title={`Transaction ${selected?.transactionId ?? ""}`}
        onClose={() => setSelected(null)}
        footer={
          <button type="button" className="btn btn--secondary" onClick={() => setSelected(null)} data-autofocus>
            Close
          </button>
        }
      >
        {selected && (
          <>
          <dl className="meta-grid">
            <dt>Customer</dt>
            <dd>{selected.customerId}</dd>
            <dt>Amount</dt>
            <dd>{formatAmount(selected.amount, selected.currency)}</dd>
            <dt>Direction</dt>
            <dd>{selected.direction}</dd>
            <dt>Type and channel</dt>
            <dd>
              {selected.transactionType} · {selected.channel}
            </dd>
            <dt>Transaction time (UTC)</dt>
            <dd>
              <code>{selected.transactionTimestamp}</code>
            </dd>
            <dt>Ingested (UTC)</dt>
            <dd>
              <code>{selected.ingestedAt}</code>
            </dd>
            <dt>Monitoring</dt>
            <dd>
              <MonitoringBadge transaction={selected} />
              {selected.monitoringOutcome === "MATCHED" && (
                <>
                  {" "}
                  <Link to={`/alerts?customerId=${encodeURIComponent(selected.customerId)}`}>See this customer’s alerts</Link>
                </>
              )}
            </dd>
            <dt>Source event</dt>
            <dd>
              <code>{selected.sourceEventId}</code>
            </dd>
            <dt>Correlation ID</dt>
            <dd>
              <code>{selected.correlationId ?? "—"}</code>
            </dd>
          </dl>
          <MonitoringDetails key={selected.transactionId} transactionId={selected.transactionId} />
          </>
        )}
      </Modal>
    </section>
  );
}
