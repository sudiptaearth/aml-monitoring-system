package com.fdaml.casemgmt.dto;

import com.fdaml.casemgmt.entity.CaseAlertLink;
import com.fdaml.casemgmt.entity.CaseAssignment;
import com.fdaml.casemgmt.entity.CaseDecision;
import com.fdaml.casemgmt.entity.CaseEvidence;
import com.fdaml.casemgmt.entity.CaseStatus;
import com.fdaml.casemgmt.entity.CaseStatusChange;
import com.fdaml.casemgmt.entity.CaseTask;
import com.fdaml.casemgmt.entity.InvestigationNote;
import com.fdaml.casemgmt.rules.CaseTransition;
import java.util.List;

/**
 * Everything the investigation workspace shows, plus what this user may do next, so the portal never has to
 * repeat the permission and state rules.
 */
public record CaseDetail(CaseSummary summary, List<CaseAlertLink> alerts, List<CaseAssignment> assignments,
                         List<CaseStatusChange> statusChanges, List<InvestigationNote> notes, boolean canAssign,
                         boolean canAddNote, List<AllowedTransition> allowedTransitions, List<CaseEvidence> evidence,
                         List<CaseDecision> decisions, boolean canAddEvidence, boolean canRecordDecision,
                         List<CaseTask> tasks, boolean canManageTasks) {

    public record AllowedTransition(CaseTransition action, CaseStatus toStatus, List<String> reasonCodes,
                                    boolean rationaleRequired) {

        public static AllowedTransition from(CaseTransition t) {
            return new AllowedTransition(t, t.to(), t.reasonCodes(), t.rationaleRequired());
        }
    }
}
