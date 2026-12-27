import { ROLE_GROUPS } from "./roles";

// Screens from case study §12, by their number there. Each entry is the single source of truth
// for the screen's route, title, planned components and backing endpoints, so
// placeholders, navigation and the router stay in step.
export const SCREENS = Object.freeze({
  login: {
    number: 1, title: "Login and Authentication", path: "/login",
    components: ["LoginForm", "MfaVerification", "PasswordField", "SessionNotice"],
    purpose: "Login, MFA where configured, recovery and access-denied handling.",
    endpoints: ["POST /auth/login", "POST /auth/refresh", "POST /auth/logout", "GET /auth/me"],
  },
  dashboard: {
    number: 2, title: "Compliance Overview", path: "/",
    components: ["KpiCard", "AlertTrendChart", "CaseAgeingChart", "PriorityQueue"],
    purpose: "Open alerts, cases and checked transactions, and what to work on next.",
    endpoints: ["GET /dashboard/summary"], roles: ROLE_GROUPS.ANY,
  },
  riskProfile: {
    number: 3, title: "Customer Risk Profile", path: "/risk-profiles",
    components: ["CustomerSummary", "RiskScoreCard", "RiskFactorList", "ReviewHistory"],
    purpose: "Risk band, methodology version, factor explanations and due diligence.",
    endpoints: ["GET /customers", "GET /customers/{id}/risk-profile", "POST /customers/{id}/risk-reviews", "POST /customers/{id}/risk-assessments"],
    roles: ROLE_GROUPS.ANALYSTS,
  },
  transactions: {
    number: 4, title: "Transaction Explorer", path: "/transactions",
    components: ["TransactionTable", "DateRangeFilter", "AmountFilter", "TransactionDetails"],
    purpose: "Search transactions and see what monitoring found.",
    endpoints: ["GET /transactions"],
    roles: ROLE_GROUPS.ANALYSTS,
  },
  alertQueue: {
    number: 5, title: "Alert Queue", path: "/alerts",
    components: ["AlertTable", "SeverityBadge", "RuleFilter", "AssignmentAction"],
    purpose: "Review alerts, most severe first. Open one to assign it, close it or open a case.",
    endpoints: ["GET /alerts"], roles: ROLE_GROUPS.ALERT_READERS,
  },
  alertDetails: {
    number: 6, title: "Alert Details", path: "/alerts/:alertId",
    components: ["AlertSummary", "MatchedRulePanel", "TransactionEvidence", "DispositionForm"],
    purpose: "Why this alert was raised, the transactions behind it and what was decided.",
    endpoints: ["GET /alerts/{id}", "POST /alerts/{id}/assignments", "POST /alerts/{id}/dispositions"], roles: ROLE_GROUPS.ALERT_READERS,
  },
  rules: {
    number: 7, title: "Rule Management", path: "/rules",
    components: ["RuleTable", "RuleEditor", "ParameterForm", "ApprovalStatus"],
    purpose: "The rules checked against every transaction, and changes to their thresholds.",
    endpoints: ["GET /rules", "POST /rules/{code}/versions", "POST /rules/{code}/versions/{version}/decision"],
    roles: ROLE_GROUPS.RULE_GOVERNANCE,
  },
  caseQueue: {
    number: 9, title: "Case Management Queue", path: "/cases",
    components: ["CaseTable", "OwnerFilter", "DueDateBadge", "BulkAssignment"],
    purpose: "Filter by owner, state, priority, ageing and deadline.",
    endpoints: ["GET /cases", "POST /cases", "POST /cases/{id}/assignments"], roles: ROLE_GROUPS.INVESTIGATORS,
  },
  investigationWorkspace: {
    number: 10, title: "Investigation Workspace", path: "/investigations/:caseId",
    components: ["CaseHeader", "LinkedAlerts", "TransactionTimeline", "InvestigationNotes"],
    purpose: "Controlled workspace for evidence, findings, tasks and history.",
    endpoints: ["GET /cases/{id}", "POST /cases/{id}/assignments", "POST /cases/{id}/status-changes", "POST /cases/{id}/notes"], roles: ROLE_GROUPS.INVESTIGATORS,
  },
  evidence: {
    number: 11, title: "Evidence and Documents", path: "/investigations/:caseId/evidence",
    components: ["EvidenceList", "SecureDocumentViewer", "MetadataPanel", "AccessHistory"],
    purpose: "The alerts linked to this case, why they were raised and the transactions behind them.",
    endpoints: ["GET /cases/{id}", "GET /alerts/{id}"], roles: ROLE_GROUPS.INVESTIGATORS,
  },
  reportPreparation: {
    number: 14, title: "Compliance Report Preparation", path: "/reports/new",
    components: ["ReportForm", "CaseReference", "FieldValidation", "ReportPreview"],
    purpose: "Assemble report fields and validate before review.",
    endpoints: ["POST /compliance-reports"], roles: ROLE_GROUPS.REVIEWERS,
  },
  reportApproval: {
    number: 15, title: "Report Approval and Submission", path: "/reports/:reportId",
    components: ["ReportReview", "ApprovalAction", "SubmissionStatus", "AcknowledgmentHistory"],
    purpose: "Record approval, submission reference, acknowledgment and amendments.",
    endpoints: ["GET /compliance-reports", "GET /compliance-reports/{id}", "POST /compliance-reports/{id}/approve"], roles: ROLE_GROUPS.REPORTERS,
  },
  analytics: {
    number: 16, title: "Operational Analytics", path: "/analytics",
    components: ["TrendChart", "AgeingBuckets", "DispositionBreakdown", "DateRangePicker"],
    purpose: "Current authorized workload counts; trends and ageing are not yet available.",
    endpoints: ["GET /dashboard/summary"], roles: ROLE_GROUPS.METRICS,
  },
  audit: {
    number: 17, title: "Audit Trail Viewer", path: "/audit",
    components: ["AuditTable", "ActorFilter", "ActionFilter", "EventDetails"],
    purpose: "Search audit events, inspect changes and correlated operations.",
    endpoints: ["GET /audit-events"], roles: ROLE_GROUPS.AUDIT,
  },
  users: {
    number: 18, title: "User and Role Administration", path: "/admin/users",
    components: ["UserTable", "RoleEditor", "PermissionMatrix", "MfaStatus"],
    purpose: "Manage accounts and permissions under strict controls.",
    endpoints: ["GET /api/v1/users", "GET /api/v1/roles", "PUT /api/v1/users/{id}/roles", "PUT /api/v1/users/{id}/status"], roles: ROLE_GROUPS.ADMIN,
  },
  notifications: {
    number: 19, title: "Notifications and Tasks", path: "/notifications",
    components: ["NotificationList", "TaskList", "DeadlineBadge", "MarkAsRead"],
    purpose: "Assignments, reminders, overdue tasks and system events.",
    endpoints: ["GET /notifications", "POST /notifications/{id}/read"], roles: ROLE_GROUPS.INVESTIGATORS,
  },
  settings: {
    number: 20, title: "System Settings and Governance", path: "/admin/settings",
    components: ["RetentionSettings", "ExportPolicy", "SystemHealth", "GovernanceHistory"],
    purpose: "Approved settings, retention, export controls and service health.",
    endpoints: ["(settings API, to be defined)"], roles: ROLE_GROUPS.ADMIN,
  },
});
