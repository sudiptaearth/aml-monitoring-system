package com.fdaml.alert.rules;

import com.fdaml.alert.entity.Alert;
import com.fdaml.alert.entity.AlertStatus;
import com.fdaml.common.audit.Actor;
import java.util.EnumSet;
import java.util.Set;

/**
 * Who may work an alert (§16). Analysts pick up unassigned alerts and work their own; senior investigators and managers
 * may work any. Auditors only read. Once a case is open the case decides what happens to the alert.
 */
public final class AlertAccess {

    private static final Set<AlertStatus> WORKABLE =
            EnumSet.of(AlertStatus.NEW, AlertStatus.IN_REVIEW, AlertStatus.ESCALATED);

    private AlertAccess() {
    }

    public static boolean canAssign(Actor actor, Alert alert) {
        return isWorkable(alert) && (isReviewer(actor)
                || isAnalyst(actor) && (alert.getAssignee() == null || isOwner(actor, alert)));
    }

    public static boolean canClose(Actor actor, Alert alert) {
        return isWorkable(alert) && (isReviewer(actor) || isAnalyst(actor) && isOwner(actor, alert));
    }

    public static boolean isWorkable(Alert alert) {
        return WORKABLE.contains(alert.getStatus());
    }

    private static boolean isOwner(Actor actor, Alert alert) {
        return actor.userId().equals(alert.getAssignee());
    }

    private static boolean isAnalyst(Actor actor) {
        return actor.hasAnyRole("AML_ANALYST", "FRAUD_ANALYST");
    }

    private static boolean isReviewer(Actor actor) {
        return actor.hasAnyRole("SENIOR_INVESTIGATOR", "COMPLIANCE_MANAGER");
    }
}
