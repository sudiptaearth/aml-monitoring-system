import { useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { FilterPanel } from "../../components/common/FilterPanel";
import { PageHeader } from "../../components/common/PageHeader";
import { getStatusMeta } from "../../components/common/StatusBadge";
import { SCREENS } from "../../config/screens";
import { usePagedQuery } from "../../hooks/usePagedQuery";
import { caseService } from "../../services/caseService";
import { filtersFromUrl } from "../../utils/urlFilters";
import { CASE_STATUSES, PRIORITIES, humanize } from "./caseLabels";
import { CaseTable } from "./CaseTable";
import { CreateCaseDialog } from "./CreateCaseDialog";

const FILTERS = [
  {
    name: "status",
    label: "Status",
    type: "select",
    options: [
      { value: "OPEN", label: "All open" },
      ...CASE_STATUSES.map((s) => ({ value: s, label: getStatusMeta("case", s).label })),
    ],
  },
  { name: "priority", label: "Priority", type: "select", options: PRIORITIES.map((p) => ({ value: p, label: humanize(p) })) },
  {
    name: "owner",
    label: "Owner",
    type: "select",
    options: [
      { value: "me", label: "Me" },
      { value: "unassigned", label: "Unassigned" },
    ],
  },
  { name: "alertId", label: "Alert ID", type: "text" },
];

// "All open" covers several statuses; the service takes it as its own parameter.
function searchCases({ status, ...params }) {
  return caseService.getCases(status === "OPEN" ? { ...params, open: true } : { ...params, ...(status && { status }) });
}

/**
 * Screen 9 (§12). Opening /cases?fromAlert=<id>&customerId=<id>&priority=<level>
 * starts a new case with those details filled in; Alert Details links here.
 */
export function CaseQueuePage() {
  const navigate = useNavigate();
  const [params, setParams] = useSearchParams();
  const fromAlert = params.get("fromAlert");
  const [creating, setCreating] = useState(false);
  const query = usePagedQuery(searchCases, {
    initialFilters: filtersFromUrl(params, ["status", "owner"]),
  });

  function closeDialog() {
    setCreating(false);
    if (fromAlert) setParams({}, { replace: true });
  }

  return (
    <section className="page" aria-labelledby="page-title">
      <PageHeader
        title={SCREENS.caseQueue.title}
        subtitle="Open, assign and follow cases."
        breadcrumbs={[{ label: "Cases" }]}
        actions={[{ label: "New case", onClick: () => setCreating(true) }]}
      />
      <FilterPanel fields={FILTERS} values={query.filters} onApply={query.setFilters} />
      <CaseTable query={query} caption="Cases" emptyMessage="No cases to show. Use New case to open one." />
      {(creating || fromAlert) && (
        <CreateCaseDialog
          initial={fromAlert ? { alertId: fromAlert, customerId: params.get("customerId"), priority: params.get("priority") } : {}}
          onCreated={(created) => navigate(`/investigations/${encodeURIComponent(created.caseId)}`, { replace: !!fromAlert })}
          onClose={closeDialog}
        />
      )}
    </section>
  );
}
