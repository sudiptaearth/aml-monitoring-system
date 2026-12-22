import { useState } from "react";
import { DataTable } from "../../components/common/DataTable";
import { PageHeader } from "../../components/common/PageHeader";
import { SuccessNotice } from "../../components/common/StateViews";
import { StatusBadge } from "../../components/common/StatusBadge";
import { ROLE_GROUPS } from "../../config/roles";
import { SCREENS } from "../../config/screens";
import { useApiQuery } from "../../hooks/useApiQuery";
import { useAuth } from "../../hooks/useAuth";
import { ruleService } from "../../services/ruleService";
import { ProposeRuleChangeDialog } from "./ProposeRuleChangeDialog";
import { RuleDetailsDialog } from "./RuleDetailsDialog";

const COLUMNS = [
  { key: "ruleCode", header: "Rule", render: (r) => <code>{r.ruleCode}</code> },
  { key: "ruleName", header: "Name" },
  { key: "ruleVersion", header: "Version", align: "right" },
  { key: "status", header: "Status", render: (r) => <StatusBadge domain="rule" status={r.status} /> },
  { key: "severity", header: "Severity", render: (r) => <StatusBadge domain="severity" status={r.severity} /> },
  { key: "effectiveFrom", header: "Effective from" },
];

/**
 * Screen 7 (§12): every version of every rule. Administrators and managers propose
 * threshold changes; a different one of them approves (§7).
 */
export function RuleManagementPage() {
  const { user, hasAnyRole } = useAuth();
  const query = useApiQuery(() => ruleService.list());
  const [selected, setSelected] = useState(null);
  const [proposing, setProposing] = useState(false);
  const [notice, setNotice] = useState(null);

  const rows = query.data?.content ?? [];
  const governs = hasAnyRole(ROLE_GROUPS.RULE_APPROVERS);
  const withStatus = (status) => rows.find((r) => r.ruleCode === selected?.ruleCode && r.status === status);
  const canPropose = governs && selected?.status === "ACTIVE" && !withStatus("PENDING_APPROVAL");
  const canDecide = governs && selected?.status === "PENDING_APPROVAL";

  function close() {
    setSelected(null);
    setProposing(false);
  }

  async function run(request, message) {
    setNotice(null);
    await request;
    close();
    setNotice(message);
    query.reload();
  }

  return (
    <section className="page" aria-labelledby="page-title">
      <PageHeader
        title={SCREENS.rules.title}
        subtitle={SCREENS.rules.purpose}
        breadcrumbs={[{ label: "Rule Management" }]}
      />
      {notice && <SuccessNotice>{notice}</SuccessNotice>}
      <DataTable
        caption="Monitoring rules"
        columns={COLUMNS}
        rows={rows}
        rowKey={(r) => `${r.ruleCode}-${r.ruleVersion}`}
        loading={query.loading}
        error={query.error}
        onRetry={query.reload}
        size={Math.max(rows.length, 1)}
        totalElements={rows.length}
        onRowClick={setSelected}
        emptyMessage="No rules are set up."
      />
      {selected && !proposing && (
        <RuleDetailsDialog
          rule={selected}
          active={withStatus("ACTIVE")}
          isOwnProposal={selected.createdBy === user?.userId}
          onPropose={canPropose ? () => setProposing(true) : undefined}
          onDecide={
            canDecide
              ? (approve) =>
                  run(
                    ruleService.decide(selected.ruleCode, selected.ruleVersion, approve),
                    approve
                      ? `${selected.ruleCode} version ${selected.ruleVersion} is now in force.`
                      : `The change to ${selected.ruleCode} was turned down.`,
                  )
              : undefined
          }
          onClose={close}
        />
      )}
      {selected && proposing && (
        <ProposeRuleChangeDialog
          rule={selected}
          onSubmit={(change) =>
            run(ruleService.proposeChange(selected.ruleCode, change), `The change to ${selected.ruleCode} is waiting for approval.`)
          }
          onClose={close}
        />
      )}
    </section>
  );
}
