import { PageHeader } from "../../components/common/PageHeader";
import { AuditTable } from "../../components/common/AuditTable";
import { usePagedQuery } from "../../hooks/usePagedQuery";
import { useAuth } from "../../hooks/useAuth";
import { auditService } from "../../services/auditService";
import { ROLES } from "../../config/roles";
import { SCREENS } from "../../config/screens";

// Screen 17 (§12): search audit events and inspect details. Read-only by design.
export function AuditPage() {
  const { hasAnyRole } = useAuth();
  const query = usePagedQuery((params) => auditService.search(params), {
    initialSort: { field: "timestamp", direction: "desc" },
  });
  const canViewDetails = hasAnyRole([ROLES.AUDITOR, ROLES.COMPLIANCE_MANAGER, ROLES.COMPLIANCE_ADMIN]);

  return (
    <section className="page" aria-labelledby="page-title">
      <PageHeader title={SCREENS.audit.title} subtitle={SCREENS.audit.purpose} breadcrumbs={[{ label: "Audit Trail" }]} />
      <AuditTable query={query} canViewDetails={canViewDetails} />
    </section>
  );
}
