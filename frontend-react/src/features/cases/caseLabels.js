export const PRIORITIES = ["LOW", "MEDIUM", "HIGH", "CRITICAL"];

export const CASE_STATUSES = [
  "NEW",
  "ASSIGNED",
  "UNDER_INVESTIGATION",
  "INFORMATION_REQUESTED",
  "ESCALATED",
  "PENDING_APPROVAL",
  "CLOSED_REVIEWED",
  "REOPENED",
];

// Button text for the status changes case-management-service offers (allowedTransitions[].action).
export const ACTION_LABELS = {
  START: "Start investigation",
  REQUEST_INFORMATION: "Request information",
  RESUME: "Resume investigation",
  ESCALATE: "Escalate",
  SUBMIT: "Submit for approval",
  SUBMIT_ESCALATED: "Submit for approval",
  RETURN: "Return for more work",
  CLOSE: "Close case",
  REOPEN: "Reopen case",
};

/** "SOURCE_OF_FUNDS" becomes "Source of funds". */
export function humanize(code) {
  const text = String(code ?? "").replaceAll("_", " ").toLowerCase();
  return text.charAt(0).toUpperCase() + text.slice(1);
}
