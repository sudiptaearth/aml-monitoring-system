// Roles from case study §2. The backend owns the authoritative list; these
// codes must match the role claims the identity service issues.
export const ROLES = Object.freeze({
  COMPLIANCE_ADMIN: "COMPLIANCE_ADMIN",
  AML_ANALYST: "AML_ANALYST",
  SENIOR_INVESTIGATOR: "SENIOR_INVESTIGATOR",
  COMPLIANCE_MANAGER: "COMPLIANCE_MANAGER",
  FRAUD_ANALYST: "FRAUD_ANALYST",
  AUDITOR: "AUDITOR",
  READ_ONLY_MANAGEMENT: "READ_ONLY_MANAGEMENT",
});

export const ROLE_LABELS = Object.freeze({
  COMPLIANCE_ADMIN: "Compliance Administrator",
  AML_ANALYST: "AML Analyst",
  SENIOR_INVESTIGATOR: "Senior Investigator",
  COMPLIANCE_MANAGER: "Compliance Manager / MLRO",
  FRAUD_ANALYST: "Fraud Analyst",
  AUDITOR: "Auditor",
  READ_ONLY_MANAGEMENT: "Read-only Management",
});

const R = ROLES;

// Role groups used for navigation guards. These only decide what the UI shows;
// every service still enforces authorization (case study §12, §16).
export const ROLE_GROUPS = Object.freeze({
  ANY: Object.values(R),
  ANALYSTS: [R.AML_ANALYST, R.FRAUD_ANALYST, R.SENIOR_INVESTIGATOR, R.COMPLIANCE_MANAGER],
  ALERT_READERS: [R.AML_ANALYST, R.FRAUD_ANALYST, R.SENIOR_INVESTIGATOR, R.COMPLIANCE_MANAGER, R.AUDITOR],
  INVESTIGATORS: [R.AML_ANALYST, R.SENIOR_INVESTIGATOR, R.COMPLIANCE_MANAGER],
  REVIEWERS: [R.SENIOR_INVESTIGATOR, R.COMPLIANCE_MANAGER],
  REPORTERS: [R.SENIOR_INVESTIGATOR, R.COMPLIANCE_MANAGER, R.AUDITOR, R.READ_ONLY_MANAGEMENT],
  RULE_GOVERNANCE: [R.COMPLIANCE_ADMIN, R.COMPLIANCE_MANAGER, R.SENIOR_INVESTIGATOR, R.FRAUD_ANALYST, R.AML_ANALYST],
  RULE_APPROVERS: [R.COMPLIANCE_ADMIN, R.COMPLIANCE_MANAGER],
  METRICS: [R.COMPLIANCE_MANAGER, R.SENIOR_INVESTIGATOR, R.READ_ONLY_MANAGEMENT, R.AUDITOR, R.COMPLIANCE_ADMIN],
  AUDIT: [R.AUDITOR, R.COMPLIANCE_MANAGER, R.COMPLIANCE_ADMIN, R.SENIOR_INVESTIGATOR, R.AML_ANALYST],
  ADMIN: [R.COMPLIANCE_ADMIN],
});

export function hasAnyRole(user, roles) {
  if (!roles || roles.length === 0) return true;
  if (!user?.roles) return false;
  return user.roles.some((role) => roles.includes(role));
}
