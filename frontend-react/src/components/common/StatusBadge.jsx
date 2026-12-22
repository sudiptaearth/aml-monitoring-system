// Standardized alert, case and report states (§7, §8, §9). Each status has a
// tone (colour) and its text label, so state never depends on colour alone.
const STATUS = {
  alert: {
    NEW: ["New", "info"],
    IN_REVIEW: ["In review", "progress"],
    ESCALATED: ["Escalated", "warning"],
    LINKED_TO_CASE: ["Linked to case", "progress"],
    CLOSED_FALSE_POSITIVE: ["Closed: false positive", "neutral"],
    CLOSED_NO_CONCERN: ["Closed: no concern", "neutral"],
    CLOSED_WITH_CASE: ["Closed with case", "neutral"],
  },
  case: {
    NEW: ["New", "info"],
    ASSIGNED: ["Assigned", "progress"],
    UNDER_INVESTIGATION: ["Under investigation", "progress"],
    INFORMATION_REQUESTED: ["Information requested", "warning"],
    ESCALATED: ["Escalated", "warning"],
    PENDING_APPROVAL: ["Pending approval", "attention"],
    CLOSED_REVIEWED: ["Closed — reviewed", "neutral"],
    REOPENED: ["Reopened", "danger"],
  },
  report: {
    DRAFT: ["Draft", "info"],
    PENDING_APPROVAL: ["Pending approval", "attention"],
    RETURNED: ["Returned for correction", "warning"],
    APPROVED: ["Approved", "success"],
    SUBMITTED: ["Submitted", "progress"],
    ACKNOWLEDGED: ["Acknowledged", "success"],
    AMENDED: ["Amended", "info"],
  },
  rule: {
    DRAFT: ["Draft", "info"],
    PENDING_APPROVAL: ["Pending approval", "attention"],
    ACTIVE: ["Active", "success"],
    RETIRED: ["Retired", "neutral"],
    REJECTED: ["Rejected", "neutral"],
  },
  transaction: {
    RECEIVED: ["Received", "info"],
    VALIDATED: ["Validated", "info"],
    MONITORING_PENDING: ["Monitoring pending", "progress"],
    MONITORED: ["Monitored", "success"],
    QUARANTINED: ["Quarantined", "warning"],
    FAILED: ["Failed", "danger"],
  },
  // What the monitoring rules said about a transaction.
  outcome: {
    MATCHED: ["Rule matched", "warning"],
    NO_MATCH: ["Checked: no match", "success"],
  },
  severity: {
    LOW: ["Low", "neutral"],
    INFORMATIONAL: ["Informational", "neutral"],
    MEDIUM: ["Medium", "warning"],
    HIGH: ["High", "danger"],
    CRITICAL: ["Critical", "critical"],
  },
};

export const STATUS_DOMAINS = Object.keys(STATUS);

export function getStatusMeta(domain, status) {
  const entry = STATUS[domain]?.[status];
  if (entry) return { label: entry[0], tone: entry[1] };
  const fallback = status ? String(status).replaceAll("_", " ").toLowerCase() : "unknown";
  return { label: fallback.charAt(0).toUpperCase() + fallback.slice(1), tone: "neutral" };
}

export function StatusBadge({ domain, status }) {
  const { label, tone } = getStatusMeta(domain, status);
  return (
    <span className={`badge badge--${tone}`} data-status={status}>
      {label}
    </span>
  );
}
