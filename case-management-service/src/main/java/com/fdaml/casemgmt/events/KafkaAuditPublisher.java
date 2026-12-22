package com.fdaml.casemgmt.events;

import com.fdaml.common.events.AuditEventV1;
import com.fdaml.common.events.EventEnvelope;
import com.fdaml.common.events.Topics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publishes {@link AuditEventV1} wrapped in an {@link EventEnvelope} as JSON to {@link Topics#AUDIT_EVENTS},
 * keyed by entity id. A broker outage is logged and does not block case work (Phase 6 adds an outbox for
 * guaranteed delivery).
 */
@Component
@ConditionalOnProperty(prefix = "fdaml.audit", name = "kafka-enabled", havingValue = "true", matchIfMissing = true)
public class KafkaAuditPublisher implements AuditPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaAuditPublisher.class);
    private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules().build();
    private static final String PRODUCER = "case-management-service";

    private final KafkaTemplate<String, String> kafka;

    public KafkaAuditPublisher(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    @Override
    public void publish(AuditEventV1 event) {
        try {
            EventEnvelope<AuditEventV1> envelope = EventEnvelope.wrap(event, PRODUCER, event.correlationId());
            kafka.send(Topics.AUDIT_EVENTS, event.entityId(), JSON.writeValueAsString(envelope))
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            log.warn("Audit event {} not delivered: {}", event.action(), ex.getMessage());
                        }
                    });
        } catch (RuntimeException ex) {
            log.warn("Audit event {} not sent: {}", event.action(), ex.getMessage());
        }
    }
}
