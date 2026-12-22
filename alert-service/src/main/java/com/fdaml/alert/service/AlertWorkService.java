package com.fdaml.alert.service;

import com.fdaml.alert.config.AlertProperties;
import com.fdaml.alert.config.AlertProperties.Assignee;
import com.fdaml.alert.dto.AssignAlertRequest;
import com.fdaml.alert.dto.DispositionRequest;
import com.fdaml.alert.entity.Alert;
import com.fdaml.alert.entity.AlertAction;
import com.fdaml.alert.entity.AlertStatus;
import com.fdaml.alert.repository.AlertActionRepository;
import com.fdaml.alert.repository.AlertRepository;
import com.fdaml.alert.rules.AlertAccess;
import com.fdaml.common.audit.Actor;
import com.fdaml.common.audit.AuditTrail;
import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.common.events.CaseAlertLinkedV1;
import com.fdaml.common.events.CaseStatusChangedV1;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Assigns and closes alerts, and follows the case an alert was linked to (§7). Changes people make are audited here;
 * changes that follow a case are already in the audit trail as case events.
 */
@Service
public class AlertWorkService {

    private static final Logger log = LoggerFactory.getLogger(AlertWorkService.class);
    private static final String ENTITY = "ALERT";
    private static final String ALERT_ASSIGNED = "ALERT_ASSIGNED";
    private static final String ALERT_CLOSED = "ALERT_CLOSED";

    private final AlertRepository alerts;
    private final AlertActionRepository actions;
    private final AuditTrail audit;
    private final List<Assignee> assignees;
    private final Clock clock;

    public AlertWorkService(AlertRepository alerts, AlertActionRepository actions, AuditTrail audit,
                            AlertProperties properties, Clock clock) {
        this.alerts = alerts;
        this.actions = actions;
        this.audit = audit;
        this.assignees = properties.assignees();
        this.clock = clock;
    }

    public List<Assignee> assignees() {
        return assignees;
    }

    @Transactional
    public void assign(Actor actor, String alertId, AssignAlertRequest request) {
        Alert alert = find(alertId);
        if (AlertAccess.isWorkable(alert) && !AlertAccess.canAssign(actor, alert)) {
            audit.denied(actor, ALERT_ASSIGNED, ENTITY, alertId);
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        requireWorkable(alert, request.version());
        Assignee assignee = assignees.stream().filter(a -> a.userId().equals(request.assigneeId())).findFirst()
                .orElseThrow(() -> new ApiException(ErrorCode.BUSINESS_RULE_VIOLATION,
                        "Alerts cannot be assigned to this user"));
        if (assignee.userId().equals(alert.getAssignee())) {
            throw new ApiException(ErrorCode.BUSINESS_RULE_VIOLATION, "The alert is already assigned to this user");
        }
        Instant now = now();
        alert.assignTo(assignee.userId(), assignee.displayName(), now);
        record(alert, AlertAction.Type.ASSIGNED, assignee.displayName(), actor.userId(), actor.name(), now);
        audit.changed(actor, ALERT_ASSIGNED, ENTITY, alertId, null);
    }

    @Transactional
    public void close(Actor actor, String alertId, DispositionRequest request) {
        Alert alert = find(alertId);
        if (AlertAccess.isWorkable(alert) && !AlertAccess.canClose(actor, alert)) {
            audit.denied(actor, ALERT_CLOSED, ENTITY, alertId);
            throw new ApiException(ErrorCode.FORBIDDEN, "Assign the alert to yourself before closing it");
        }
        requireWorkable(alert, request.version());
        boolean falsePositive = request.outcome() == DispositionRequest.Outcome.FALSE_POSITIVE;
        Instant now = now();
        alert.moveTo(falsePositive ? AlertStatus.CLOSED_FALSE_POSITIVE : AlertStatus.CLOSED_NO_CONCERN, now);
        record(alert, falsePositive ? AlertAction.Type.CLOSED_FALSE_POSITIVE : AlertAction.Type.CLOSED_NO_CONCERN,
                request.rationale().trim(), actor.userId(), actor.name(), now);
        audit.changed(actor, ALERT_CLOSED, ENTITY, alertId, request.outcome().name());
    }

    /** A case was opened from this alert. Receiving the same event again changes nothing. */
    @Transactional
    public void linkToCase(CaseAlertLinkedV1 event) {
        Alert alert = Alert.databaseId(event.alertId()).flatMap(alerts::findById).orElse(null);
        if (alert == null) {
            log.warn("Case {} names alert {}, which does not exist", event.caseId(), event.alertId());
            return;
        }
        if (event.caseId().equals(alert.getCaseId())) {
            return;
        }
        Instant now = now();
        alert.linkToCase(event.caseId(), now);
        record(alert, AlertAction.Type.LINKED_TO_CASE, event.caseId(), event.actorId(), event.actorName(), now);
    }

    /** The alert closes with its case and opens again if the case is reopened. */
    @Transactional
    public void followCase(CaseStatusChangedV1 event) {
        boolean closed = "CLOSED_REVIEWED".equals(event.toStatus());
        if (!closed && !"REOPENED".equals(event.toStatus())) {
            return;
        }
        AlertStatus next = closed ? AlertStatus.CLOSED_WITH_CASE : AlertStatus.LINKED_TO_CASE;
        Instant now = now();
        for (Alert alert : alerts.findByCaseId(event.caseId())) {
            if (alert.getStatus() != next) {
                alert.moveTo(next, now);
                record(alert, closed ? AlertAction.Type.CASE_CLOSED : AlertAction.Type.CASE_REOPENED, event.caseId(),
                        event.actorId(), event.actorName(), now);
            }
        }
    }

    private Alert find(String alertId) {
        return Alert.databaseId(alertId).flatMap(alerts::findById)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
    }

    private static void requireWorkable(Alert alert, long version) {
        if (alert.getVersion() != version) {
            throw new ApiException(ErrorCode.CONFLICT, "The alert has changed since you opened it. Try again");
        }
        if (!AlertAccess.isWorkable(alert)) {
            throw new ApiException(ErrorCode.CONFLICT, "The alert is closed or already belongs to a case");
        }
    }

    private void record(Alert alert, AlertAction.Type type, String detail, String actorId, String actorName,
                        Instant at) {
        actions.save(new AlertAction(alert.getId(), type, detail, actorId, actorName, at));
    }

    /** Column precision is microseconds. */
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
