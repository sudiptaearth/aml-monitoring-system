package com.fdaml.casemgmt.rules;

import static com.fdaml.casemgmt.entity.CaseStatus.ASSIGNED;
import static com.fdaml.casemgmt.entity.CaseStatus.CLOSED_REVIEWED;
import static com.fdaml.casemgmt.entity.CaseStatus.ESCALATED;
import static com.fdaml.casemgmt.entity.CaseStatus.INFORMATION_REQUESTED;
import static com.fdaml.casemgmt.entity.CaseStatus.PENDING_APPROVAL;
import static com.fdaml.casemgmt.entity.CaseStatus.REOPENED;
import static com.fdaml.casemgmt.entity.CaseStatus.UNDER_INVESTIGATION;

import com.fdaml.casemgmt.entity.CaseStatus;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Every status change a user can ask for (docs/architecture.md, "Case state machine"). Anything not listed is
 * rejected with 409. NEW and REOPENED become ASSIGNED through an assignment, not through this list.
 */
public enum CaseTransition {

    START(ASSIGNED, UNDER_INVESTIGATION, By.OWNER_OR_REVIEWER, false),
    REQUEST_INFORMATION(UNDER_INVESTIGATION, INFORMATION_REQUESTED, By.OWNER_OR_REVIEWER, false,
            "CUSTOMER_DOCUMENTS", "SOURCE_OF_FUNDS", "COUNTERPARTY_DETAILS", "INTERNAL_RECORDS"),
    RESUME(INFORMATION_REQUESTED, UNDER_INVESTIGATION, By.OWNER_OR_REVIEWER, false,
            "INFORMATION_RECEIVED", "NO_RESPONSE"),
    ESCALATE(UNDER_INVESTIGATION, ESCALATED, By.OWNER_OR_REVIEWER, true,
            "COMPLEX_PATTERN", "HIGH_RISK_CUSTOMER", "OUTSIDE_AUTHORITY"),
    SUBMIT(UNDER_INVESTIGATION, PENDING_APPROVAL, By.OWNER_OR_REVIEWER, true,
            "RECOMMEND_NO_ACTION", "RECOMMEND_MONITORING", "RECOMMEND_REPORT_REVIEW"),
    SUBMIT_ESCALATED(ESCALATED, PENDING_APPROVAL, By.REVIEWER, true,
            "RECOMMEND_NO_ACTION", "RECOMMEND_MONITORING", "RECOMMEND_REPORT_REVIEW"),
    RETURN(PENDING_APPROVAL, UNDER_INVESTIGATION, By.REVIEWER, true,
            "MORE_EVIDENCE_NEEDED", "RATIONALE_INCOMPLETE"),
    CLOSE(PENDING_APPROVAL, CLOSED_REVIEWED, By.INDEPENDENT_REVIEWER, true,
            "NO_CONCERN", "FALSE_POSITIVE", "CONTINUED_MONITORING", "REPORT_REVIEW_NEEDED"),
    REOPEN(CLOSED_REVIEWED, REOPENED, By.MANAGER, true,
            "NEW_INFORMATION", "QUALITY_REVIEW", "CLOSED_IN_ERROR");

    /** Who may make the change. */
    public enum By {
        OWNER_OR_REVIEWER,
        REVIEWER,
        /** A reviewer who neither owns the case nor submitted it for approval (maker-checker). */
        INDEPENDENT_REVIEWER,
        MANAGER
    }

    private final CaseStatus from;
    private final CaseStatus to;
    private final By by;
    private final boolean rationaleRequired;
    private final List<String> reasonCodes;

    CaseTransition(CaseStatus from, CaseStatus to, By by, boolean rationaleRequired, String... reasonCodes) {
        this.from = from;
        this.to = to;
        this.by = by;
        this.rationaleRequired = rationaleRequired;
        this.reasonCodes = List.of(reasonCodes);
    }

    public static Optional<CaseTransition> find(CaseStatus from, CaseStatus to) {
        return Arrays.stream(values()).filter(t -> t.from == from && t.to == to).findFirst();
    }

    public static List<CaseTransition> from(CaseStatus status) {
        return Arrays.stream(values()).filter(t -> t.from == status).toList();
    }

    public CaseStatus to() {
        return to;
    }

    public By by() {
        return by;
    }

    public boolean rationaleRequired() {
        return rationaleRequired;
    }

    public List<String> reasonCodes() {
        return reasonCodes;
    }
}
