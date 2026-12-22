package com.fdaml.alert.events;

import com.fdaml.alert.service.AlertRecorder;
import com.fdaml.common.events.EventEnvelope;
import com.fdaml.common.events.RuleMatchedV1;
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

/** Records each rule match as an alert, then announces new alerts. Safe to receive the same match twice. */
@Component
@ConditionalOnProperty(prefix = "fdaml.alert", name = "kafka-enabled", havingValue = "true", matchIfMissing = true)
public class RuleMatchedConsumer {

    private static final Logger log = LoggerFactory.getLogger(RuleMatchedConsumer.class);
    private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
    private static final TypeReference<EventEnvelope<RuleMatchedV1>> TYPE = new TypeReference<>() {
    };

    private final AlertRecorder recorder;
    private final AlertCreatedPublisher publisher;

    public RuleMatchedConsumer(AlertRecorder recorder, AlertCreatedPublisher publisher) {
        this.recorder = recorder;
        this.publisher = publisher;
    }

    @KafkaListener(topics = Topics.MONITORING_RESULTS)
    public void onMessage(String json) {
        EventEnvelope<RuleMatchedV1> envelope;
        try {
            envelope = JSON.readValue(json, TYPE);
        } catch (RuntimeException ex) {
            // Skipped and logged without the payload. Phase 6 routes these to a dead-letter topic.
            log.error("Skipping unreadable rule match: {}", ex.getClass().getSimpleName());
            return;
        }
        if (!RuleMatchedV1.TYPE.equals(envelope.eventType()) || envelope.schemaVersion() != 1) {
            log.error("Skipping message with unsupported type {} v{}", envelope.eventType(), envelope.schemaVersion());
            return;
        }
        MDC.put(CorrelationId.MDC_KEY, envelope.correlationId());
        try {
            recorder.record(envelope.payload(), envelope.correlationId()).ifPresent(created -> {
                publisher.publish(created, envelope.correlationId());
                recorder.markAnnounced(created.alertId());
            });
        } finally {
            MDC.remove(CorrelationId.MDC_KEY);
        }
    }
}
