package com.fdaml.casemgmt.events;

import com.fdaml.casemgmt.entity.CaseStatus;
import com.fdaml.casemgmt.security.Actor;
import com.fdaml.common.events.AuditEventV1;
import com.fdaml.common.web.CorrelationId;
import java.time.Clock;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * The case audit vocabulary (§10). Successful changes are published once the database commit succeeds, so the
 * trail never shows a change that was rolled back. Note text and rationale stay in the case, never in the audit.
 */
@Component
public class CaseAudit {

    public static final String CASE_CREATED = "CASE_CREATED";
    public static final String CASE_ALERT_LINKED = "CASE_ALERT_LINKED";
    public static final String CASE_ASSIGNED = "CASE_ASSIGNED";
    public static final String CASE_NOTE_ADDED = "CASE_NOTE_ADDED";
    public static final String CASE_EVIDENCE_ADDED = "CASE_EVIDENCE_ADDED";
    public static final String CASE_DECISION_RECORDED = "CASE_DECISION_RECORDED";
    public static final String CASE_TASK_CREATED = "CASE_TASK_CREATED";
    public static final String CASE_TASK_COMPLETED = "CASE_TASK_COMPLETED";

    private static final String ENTITY_CASE = "CASE";
    private static final String ENTITY_ALERT = "ALERT";

    private final ApplicationEventPublisher events;
    private final AuditPublisher publisher;
    private final Clock clock;

    public CaseAudit(ApplicationEventPublisher events, AuditPublisher publisher, Clock clock) {
        this.events = events;
        this.publisher = publisher;
        this.clock = clock;
    }

    /** For example {@code CASE_ESCALATED}: the action names the new state. */
    public static String statusAction(CaseStatus toStatus) {
        return "CASE_" + toStatus.name();
    }

    /** Call inside the transaction that makes the change. */
    public void changed(Actor actor, String action, String caseId, String reasonCode) {
        events.publishEvent(new Committed(event(actor, action, ENTITY_CASE, caseId, "SUCCESS", reasonCode)));
    }

    public void alertLinked(Actor actor, String alertId) {
        events.publishEvent(new Committed(event(actor, CASE_ALERT_LINKED, ENTITY_ALERT, alertId, "SUCCESS", null)));
    }

    /** A refused attempt. Sent straight away, because the transaction is about to roll back. */
    public void denied(Actor actor, String action, String caseId) {
        publisher.publish(event(actor, action, ENTITY_CASE, caseId, "DENIED", null));
    }

    @TransactionalEventListener
    void onCommitted(Committed committed) {
        publisher.publish(committed.event());
    }

    private AuditEventV1 event(Actor actor, String action, String entityType, String entityId, String outcome,
                               String reasonCode) {
        return new AuditEventV1(actor.userId(), actor.roleList(), action, entityType, entityId, clock.instant(),
                MDC.get(CorrelationId.MDC_KEY), outcome, reasonCode);
    }

    record Committed(AuditEventV1 event) {
    }
}
