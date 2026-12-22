import { PageHeader } from "../../components/common/PageHeader";
import { usePagedQuery } from "../../hooks/usePagedQuery";
import { caseService } from "../../services/caseService";
import { CaseTable } from "../cases/CaseTable";

// Entry point for the Investigations nav item: the cases the signed-in user owns.
export function InvestigationListPage() {
  const query = usePagedQuery((p) => caseService.getCases({ ...p, owner: "me" }));
  return (
    <section className="page" aria-labelledby="page-title">
      <PageHeader
        title="My Investigations"
        subtitle="Cases assigned to you. Open one to work on it."
        breadcrumbs={[{ label: "Investigations" }]}
      />
      <CaseTable
        query={query}
        caption="My investigations"
        emptyMessage="No cases are assigned to you. Pick one up from Cases."
      />
    </section>
  );
}
