package com.fdaml.audit.events;

import com.fdaml.audit.service.AuditRecorder;
import com.fdaml.common.events.AuditEventV1;
import com.fdaml.common.events.EventEnvelope;
import com.fdaml.common.events.Topics;
import com.fdaml.common.web.CorrelationId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Consumes {@link Topics#AUDIT_EVENTS} from every service and appends each event to the chain. */
@Component
@ConditionalOnProperty(prefix = "fdaml.audit", name = "kafka-enabled", havingValue = "true", matchIfMissing = true)
public class AuditEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(AuditEventConsumer.class);
    private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
    private static final TypeReference<EventEnvelope<AuditEventV1>> TYPE = new TypeReference<>() {
    };

    private final AuditRecorder recorder;

    public AuditEventConsumer(AuditRecorder recorder) {
        this.recorder = recorder;
    }

    @KafkaListener(topics = Topics.AUDIT_EVENTS)
    public void onMessage(String json) {
        EventEnvelope<AuditEventV1> envelope;
        try {
            envelope = JSON.readValue(json, TYPE);
        } catch (RuntimeException ex) {
            // Malformed messages are skipped (logged without the payload). Phase 6 routes them to a dead-letter topic.
            log.error("Skipping unreadable audit message: {}", ex.getClass().getSimpleName());
            return;
        }
        if (!AuditEventV1.TYPE.equals(envelope.eventType()) || envelope.schemaVersion() != 1) {
            log.error("Skipping audit message with unsupported type {} v{}", envelope.eventType(),
                    envelope.schemaVersion());
            return;
        }
        MDC.put(CorrelationId.MDC_KEY, envelope.correlationId());
        try {
            recorder.record(envelope);
        } finally {
            MDC.remove(CorrelationId.MDC_KEY);
        }
    }
}
