package com.fdaml.monitoring.events;

import com.fdaml.common.events.EventEnvelope;
import com.fdaml.common.events.RuleMatchedV1;
import com.fdaml.common.events.Topics;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Sends a match to the alert service and waits for the broker, so the caller knows whether to retry. */
@Component
@ConditionalOnProperty(prefix = "fdaml.monitoring", name = "kafka-enabled", havingValue = "true", matchIfMissing = true)
public class RuleMatchPublisher {

    static final String PRODUCER = "monitoring-service";
    private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules().build();

    private final KafkaTemplate<String, String> kafka;

    public RuleMatchPublisher(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    /** Keyed by customer, so one customer's matches reach the alert service in order. */
    public void publish(RuleMatchedV1 match, String correlationId) {
        String json = JSON.writeValueAsString(new EventEnvelope<>(match.matchId(), match.eventType(),
                match.schemaVersion(), match.matchedAt(), PRODUCER, correlationId, match));
        try {
            kafka.send(Topics.MONITORING_RESULTS, match.customerId(), json).get(20, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new KafkaException("Interrupted while sending a rule match", ex);
        } catch (Exception ex) {
            throw new KafkaException("Rule match " + match.matchId() + " was not delivered", ex);
        }
    }
}
