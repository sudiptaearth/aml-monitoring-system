package com.fdaml.casemgmt.rules;

import com.fdaml.casemgmt.entity.CaseFile;
import com.fdaml.casemgmt.entity.CaseStatus;
import com.fdaml.casemgmt.security.Actor;

/**
 * Case-level permissions (§16): analysts work on their own cases, senior investigators and managers on all.
 * Analysts can also see unassigned cases, so they can pick them up, and cases they opened.
 */
public final class CaseAccess {

    private CaseAccess() {
    }

    public static boolean canView(Actor actor, CaseFile c) {
        return actor.isReviewer() || c.getOwnerId() == null || c.isOwnedBy(actor.userId())
                || c.getCreatedBy().equals(actor.userId());
    }

    /** Not while an approval is pending: changing the owner then would sidestep the independence check. */
    public static boolean canAssign(Actor actor, CaseFile c) {
        return c.getStatus() != CaseStatus.CLOSED_REVIEWED && c.getStatus() != CaseStatus.PENDING_APPROVAL
                && (actor.isReviewer() || c.getOwnerId() == null || c.isOwnedBy(actor.userId()));
    }

    public static boolean canAddNote(Actor actor, CaseFile c) {
        return c.getStatus() != CaseStatus.CLOSED_REVIEWED && canWork(actor, c);
    }

    public static boolean canAddEvidence(Actor actor, CaseFile c) {
        return c.getStatus() != CaseStatus.PENDING_APPROVAL && canAddNote(actor, c);
    }

    public static boolean canRecordDecision(Actor actor, CaseFile c, String submittedBy) {
        return actor.isManager() && c.getStatus() == CaseStatus.PENDING_APPROVAL && submittedBy != null
                && !c.isOwnedBy(actor.userId()) && !actor.userId().equals(submittedBy);
    }

    /** @param submittedBy who last sent the case for approval, or null */
    public static boolean canMove(Actor actor, CaseFile c, CaseTransition t, String submittedBy) {
        return switch (t.by()) {
            case OWNER_OR_REVIEWER -> canWork(actor, c);
            case REVIEWER -> actor.isReviewer();
            case INDEPENDENT_REVIEWER -> actor.isReviewer() && !c.isOwnedBy(actor.userId())
                    && !actor.userId().equals(submittedBy);
            case MANAGER -> actor.isManager();
        };
    }

    private static boolean canWork(Actor actor, CaseFile c) {
        return actor.isReviewer() || c.isOwnedBy(actor.userId());
    }
}
