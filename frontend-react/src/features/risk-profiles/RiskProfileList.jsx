import { Link } from "react-router-dom";
import { DataTable } from "../../components/common/DataTable";
import { FilterPanel } from "../../components/common/FilterPanel";
import { PageHeader } from "../../components/common/PageHeader";
import { RiskBadge } from "../../components/common/RiskBadge";
import { usePagedQuery } from "../../hooks/usePagedQuery";
import { customerRiskService } from "../../services/customerRiskService";
import { DILIGENCE_LABELS, REVIEW_LABELS, TYPE_LABELS, formatDate, toOptions } from "./labels";

const FILTER_FIELDS = [
  { name: "search", label: "Customer ID or name", type: "text", placeholder: "CUS-10025" },
  {
    name: "riskBand",
    label: "Risk rating",
    type: "select",
    options: toOptions({ LOW: "Low", MEDIUM: "Medium", HIGH: "High", VERY_HIGH: "Very high" }),
  },
  { name: "customerType", label: "Type", type: "select", options: toOptions(TYPE_LABELS) },
  { name: "dueDiligenceStatus", label: "Due diligence", type: "select", options: toOptions(DILIGENCE_LABELS) },
  { name: "reviewStatus", label: "Review status", type: "select", options: toOptions(REVIEW_LABELS) },
];

const COLUMNS = [
  {
    key: "customerId",
    header: "Customer",
    sortable: true,
    render: (r) => <Link to={`/risk-profiles/${encodeURIComponent(r.customerId)}`}>{r.customerId}</Link>,
  },
  { key: "displayName", header: "Name", sortable: true },
  { key: "customerType", header: "Type", render: (r) => TYPE_LABELS[r.customerType] },
  { key: "riskScore", header: "Risk", sortable: true, render: (r) => <RiskBadge band={r.riskBand} score={r.riskScore} /> },
  { key: "dueDiligenceStatus", header: "Due diligence", render: (r) => DILIGENCE_LABELS[r.dueDiligenceStatus] },
  { key: "nextReviewDueOn", header: "Next review", sortable: true, render: (r) => formatDate(r.nextReviewDueOn) },
  { key: "reviewStatus", header: "Review status", render: (r) => REVIEW_LABELS[r.reviewStatus] },
];

export function RiskProfileList() {
  const query = usePagedQuery((params) => customerRiskService.search(params), {
    initialSort: { field: "riskScore", direction: "desc" },
  });

  return (
    <section className="page" aria-labelledby="page-title">
      <PageHeader
        title="Customer Risk Profiles"
        subtitle="Customers and their current risk rating, highest risk first."
        breadcrumbs={[{ label: "Risk Profiles" }]}
      />
      <FilterPanel fields={FILTER_FIELDS} values={query.filters} onApply={query.setFilters} />
      <DataTable
        caption="Customer risk profiles"
        columns={COLUMNS}
        rows={query.rows}
        rowKey={(r) => r.customerId}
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
        emptyMessage="No customers match these filters."
      />
    </section>
  );
}
