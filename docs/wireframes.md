# FD-AML low-fidelity wireframes (20 screens)

Source: case study §11-12. Every screen shares the shell: header (logo, notifications bell, user menu) and a
role-filtered sidebar. Every list has loading, empty, error and success states and server-side pagination;
high-impact actions need confirmation and a reason. Values are illustrative synthetic data.

## Page 1. Login and Authentication
- Components: LoginForm, MfaVerification, PasswordField, SessionNotice
- Roles: All (unauthenticated)

```
+------------------------------------------+
|              Sentinel AML                |
|  +------------------------------------+  |
|  | Username [______________________]  |  |
|  | Password [______________] [show]   |  |
|  | [ Sign in ]                        |  |
|  | MFA code [______] (if configured)  |  |
|  +------------------------------------+  |
|  Session expired notice / access denied  |
+------------------------------------------+
```

## Page 2. Compliance Dashboard
- Components: KpiCard, AlertTrendChart, CaseAgeingChart, PriorityQueue
- Roles: All roles (role-filtered)

```
+--------+---------------------------------------------+
| NAV    | Compliance Overview            [date range]  |
|        | [Open alerts 128] [Active cases 36]          |
|        | [High priority 12] [Reports pending 4]       |
|        | +-- Alert trend ---+ +-- Case ageing ------+ |
|        | |  /\_/\__       | | 0-7d ### 8-30d ##   | |
|        | +------------------+ +---------------------+ |
|        | Priority work queue                          |
|        |  AL-10082  Unusual activity   HIGH  [open]   |
+--------+---------------------------------------------+
```

## Page 3. Customer Risk Profile
- Components: CustomerSummary, RiskScoreCard, RiskFactorList, ReviewHistory
- Roles: Analyst, Investigator, Manager

```
| CUS-10025  Company · DD status: REVIEW_DUE            |
| +-RiskScoreCard----+ +-Risk factors---------------+ |
| | 68  HIGH         | | Geography      w0.2  r60   | |
| | RISK-MODEL-1.3   | | Expected act.  w0.3  r90   | |
| | reasons: ACTIVITY| | ...                        | |
| +------------------+ +----------------------------+ |
| Review history: date · reviewer · band · rationale  |
| [Start review] [Record assessment]                  |
```

## Page 4. Transaction Explorer
- Components: TransactionTable, DateRangeFilter, AmountFilter, TransactionDetails
- Roles: Analyst, Fraud Analyst, Investigator

```
| Filters: [customer] [date from-to] [amount min-max]  |
|          [direction v] [status v]  [Search]          |
| TXN-ID | Customer | Time (UTC) | Amount | Ccy | Dir  |
| ...    | ...      | ...        | ...    | ... | ...  |
| < 1 2 3 >                      Details drawer ->     |
```

## Page 5. Alert Queue
- Components: AlertTable, SeverityBadge, RuleFilter, AssignmentAction
- Roles: Analyst, Fraud Analyst, Investigator

```
| Filters: [severity v] [rule v] [status v] [owner v]  |
| [ ] AL-ID | Rule   | Severity | Customer | Age | Owner |
| [ ] 10082 | TM-014 | HIGH     | CUS-1002 | 2d  | -     |
| [Assign selected to v]                    < 1 2 3 >  |
```

## Page 6. Alert Details
- Components: AlertSummary, MatchedRulePanel, TransactionEvidence, DispositionForm
- Roles: Analyst, Investigator

```
| AL-10082 · HIGH · OPEN                                |
| Matched rule: TM-014 v2  window 30d  factor 4.0       |
| Conditions met: observed 5.2x baseline (min 3 txns)   |
| Evidence: TXN-782910, TXN-...  source events, times   |
| Data-quality warnings: none   Risk profile v1.3       |
| Disposition [No concern v] Rationale [_______] [Save] |
| [Create / link case]                                  |
```

## Page 7. Rule Management
- Components: RuleTable, RuleEditor, ParameterForm, ApprovalStatus
- Roles: Admin (author), Manager (approver)

```
| Rule   | Name               | Ver | Status   | Eff. from |
| TM-014 | Activity deviation |  2  | ACTIVE   | 2026-10-01|
| Editor: parameters JSON form  [Validate]              |
| [Save draft] [Submit for review] [Compare versions]   |
```

## Page 8. Rule Simulation and Performance
- Components: SimulationForm, ResultSummary, RuleHitChart, VersionComparison
- Roles: Admin, Manager

```
| Rule [TM-014 v3 draft v]  Data range [____-____] [Run]|
| Hits: 42 (v2: 57)  Est. false-positive rate: 61%      |
| [hit chart by day]          [v2 vs v3 comparison]     |
```

## Page 9. Case Management Queue
- Components: CaseTable, OwnerFilter, DueDateBadge, BulkAssignment
- Roles: Investigator, Manager

```
| Filters: [owner v] [state v] [priority v] [ageing v]  |
| Case       | State     | Priority | Owner | Due    |    |
| CASE-00142 | ESCALATED | HIGH     | jdoe  | 2d !   |    |
| [Bulk assign v]                              < 1 2 >  |
```

## Page 10. Investigation Workspace
- Components: CaseHeader, LinkedAlerts, TransactionTimeline, InvestigationNotes
- Roles: Assigned investigator

```
| CASE-00142 · UNDER_INVESTIGATION · owner jdoe [actions]|
| Linked alerts: AL-10082, AL-10090                     |
| Timeline: txn -> alert -> assigned -> note ...        |
| Notes [___________________________] [Add note]        |
| Tasks: request KYC docs (due 24 Dec)                  |
```

## Page 11. Evidence and Documents
- Components: EvidenceList, SecureDocumentViewer, MetadataPanel, AccessHistory
- Roles: Assigned investigator, Manager

```
| File          | Ver | SHA-256  | Class.  | Uploaded by |
| statement.pdf |  2  | 9f3a...  | CONF    | jdoe        |
| [Upload]  Viewer pane (safe preview)  Access history  |
```

## Page 12. Investigation Findings
- Components: FindingsForm, ReasonCodeSelect, EvidenceReferences, SubmitForReview
- Roles: Assigned investigator

```
| Findings [________________________________]           |
| Reason codes [ACTIVITY_DEVIATION x] [+]               |
| Uncertainty [___]  Evidence refs [statement.pdf v2]   |
| Recommendation [Escalate v]     [Submit for review]   |
```

## Page 13. Escalation and Review
- Components: EscalationPanel, ReviewChecklist, DecisionDialog, ApprovalHistory
- Roles: Manager / MLRO

```
| Escalated by jdoe · recommendation: file report       |
| Checklist: [x] evidence [x] findings [ ] rationale    |
| [Return for correction] [Approve decision...]         |
| DecisionDialog: decision v, rationale (required)      |
```

## Page 14. Compliance Report Preparation
- Components: ReportForm, CaseReference, FieldValidation, ReportPreview
- Roles: Investigator, Manager

```
| Type [Suspicious activity review v] Case [CASE-00142] |
| Fields ... (validation messages inline)               |
| [Validate] [Preview] [Submit for approval]            |
```

## Page 15. Report Approval and Submission
- Components: ReportReview, ApprovalAction, SubmissionStatus, AcknowledgmentHistory
- Roles: Manager / MLRO

```
| RPT-2026-00821 · PENDING_APPROVAL · prepared by USR-104|
| [Approve] [Return]  Submission ref [________] [Record] |
| Acknowledgment / amendment history                    |
```

## Page 16. Operational Analytics
- Components: TrendChart, AgeingBuckets, DispositionBreakdown, DateRangePicker
- Roles: Manager, Management (read-only)

```
| [date range]                                          |
| Alert volume trend | Ageing buckets | Dispositions    |
| Rule performance table (hits, FP rate, by version)    |
```

## Page 17. Audit Trail Viewer
- Components: AuditTable, ActorFilter, ActionFilter, EventDetails
- Roles: Auditor, Manager, Admin

```
| Filters: [actor] [action v] [entity] [date] [corr-id] |
| Time | Actor | Role | Action | Entity | Outcome | Corr |
| Event details drawer (no tokens / PII)       < 1 2 >  |
```

## Page 18. User and Role Administration
- Components: UserTable, RoleEditor, PermissionMatrix, MfaStatus
- Roles: Admin

```
| User   | Name  | Roles         | Status | MFA | [edit]|
| jdoe   | J Doe | AML_ANALYST   | ACTIVE | on  |       |
| RoleEditor + permission matrix (changes need reason)  |
```

## Page 19. Notifications and Tasks
- Components: NotificationList, TaskList, DeadlineBadge, MarkAsRead
- Roles: All roles

```
| Notifications            | Tasks                      |
| Case assigned CASE-00142 | Request docs  due 24 Dec ! |
| [Mark as read]           | [Complete]                 |
```

## Page 20. System Settings and Governance
- Components: RetentionSettings, ExportPolicy, SystemHealth, GovernanceHistory
- Roles: Admin, Manager

```
| Retention: audit 7y, cases 5y [edit - needs approval] |
| Export policy: roles allowed [..]                     |
| Service health: identity UP, audit UP, ...            |
| Governance history (who changed what, when)           |
```
