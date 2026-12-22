package com.fdaml.alert.events;

import com.fdaml.alert.service.AlertWorkService;
import com.fdaml.common.events.CaseAlertLinkedV1;
import com.fdaml.common.events.CaseStatusChangedV1;
import com.fdaml.common.events.Topics;
import com.fdaml.common.web.CorrelationId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Keeps alerts in step with the cases opened from them. Safe to receive the same event twice. */
@Component
@ConditionalOnProperty(prefix = "fdaml.alert", name = "kafka-enabled", havingValue = "true", matchIfMissing = true)
public class CaseEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(CaseEventConsumer.class);
    private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();

    private final AlertWorkService work;

    public CaseEventConsumer(AlertWorkService work) {
        this.work = work;
    }

    @KafkaListener(topics = Topics.CASES_STATUS_CHANGED)
    public void onMessage(String json) {
        CaseAlertLinkedV1 linked = null;
        CaseStatusChangedV1 changed = null;
        String correlationId;
        try {
            JsonNode envelope = JSON.readTree(json);
            String type = envelope.path("eventType").asString("");
            int version = envelope.path("schemaVersion").asInt(0);
            correlationId = envelope.path("correlationId").asString("");
            if (CaseAlertLinkedV1.TYPE.equals(type) && version == 1) {
                linked = JSON.treeToValue(envelope.path("payload"), CaseAlertLinkedV1.class);
            } else if (CaseStatusChangedV1.TYPE.equals(type) && version == 1) {
                changed = JSON.treeToValue(envelope.path("payload"), CaseStatusChangedV1.class);
            } else {
                log.error("Skipping case event with unsupported type {} v{}", type, version);
                return;
            }
        } catch (RuntimeException ex) {
            // Skipped and logged without the payload. Phase 6 routes these to a dead-letter topic.
            log.error("Skipping unreadable case event: {}", ex.getClass().getSimpleName());
            return;
        }
        MDC.put(CorrelationId.MDC_KEY, correlationId);
        try {
            if (linked != null) {
                work.linkToCase(linked);
            } else {
                work.followCase(changed);
            }
        } finally {
            MDC.remove(CorrelationId.MDC_KEY);
        }
    }
}
