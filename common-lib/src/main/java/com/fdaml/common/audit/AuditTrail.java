package com.fdaml.common.audit;

import com.fdaml.common.events.AuditEventV1;
import com.fdaml.common.events.EventEnvelope;
import com.fdaml.common.events.Topics;
import com.fdaml.common.web.CorrelationId;
import java.time.Clock;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publishes a service's audit events (§10). A successful change is sent only after its database commit, so the trail
 * never shows a change that was rolled back. Delivery is best effort: if the broker is down the change stands and the
 * missed event is logged.
 */
public class AuditTrail {

    private static final Logger log = LoggerFactory.getLogger(AuditTrail.class);
    private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules().build();

    private final Consumer<AuditEventV1> sender;
    private final Clock clock;

    public AuditTrail(Consumer<AuditEventV1> sender, Clock clock) {
        this.sender = sender;
        this.clock = clock;
    }

    /** Sends to {@link Topics#AUDIT_EVENTS}, keyed by entity id. */
    public static AuditTrail overKafka(KafkaTemplate<String, String> kafka, String producer, Clock clock) {
        return new AuditTrail(event -> {
            String json = JSON.writeValueAsString(EventEnvelope.wrap(event, producer, event.correlationId()));
            kafka.send(Topics.AUDIT_EVENTS, event.entityId(), json).whenComplete((ok, ex) -> {
                if (ex != null) {
                    log.warn("Audit event {} not delivered: {}", event.action(), ex.getMessage());
                }
            });
        }, clock);
    }

    /** Used when Kafka is switched off, for example in tests. */
    public static AuditTrail loggingOnly(Clock clock) {
        return new AuditTrail(event -> log.info("Audit (not sent, Kafka disabled): {} {} {}", event.action(),
                event.actorId(), event.outcome()), clock);
    }

    /** Call inside the transaction that makes the change. */
    public void changed(Actor actor, String action, String entityType, String entityId, String reasonCode) {
        AuditEventV1 event = event(actor, action, entityType, entityId, "SUCCESS", reasonCode);
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            send(event);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                send(event);
            }
        });
    }

    /** A refused attempt. Sent straight away, because the transaction is about to roll back. */
    public void denied(Actor actor, String action, String entityType, String entityId) {
        send(event(actor, action, entityType, entityId, "DENIED", null));
    }

    private AuditEventV1 event(Actor actor, String action, String entityType, String entityId, String outcome,
                               String reasonCode) {
        return new AuditEventV1(actor.userId(), actor.roleList(), action, entityType, entityId, clock.instant(),
                MDC.get(CorrelationId.MDC_KEY), outcome, reasonCode);
    }

    private void send(AuditEventV1 event) {
        try {
            sender.accept(event);
        } catch (RuntimeException ex) {
            log.warn("Audit event {} not sent: {}", event.action(), ex.getMessage());
        }
    }
}
