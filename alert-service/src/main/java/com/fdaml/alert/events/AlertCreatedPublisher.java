package com.fdaml.alert.events;

import com.fdaml.common.events.AlertCreatedV1;
import com.fdaml.common.events.EventEnvelope;
import com.fdaml.common.events.Topics;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Announces a new alert on {@link Topics#ALERTS_CREATED} and waits for the broker. */
@Component
@ConditionalOnProperty(prefix = "fdaml.alert", name = "kafka-enabled", havingValue = "true", matchIfMissing = true)
public class AlertCreatedPublisher {

    static final String PRODUCER = "alert-service";
    private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules().build();

    private final KafkaTemplate<String, String> kafka;

    public AlertCreatedPublisher(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    public void publish(AlertCreatedV1 alert, String correlationId) {
        // The same alert always gets the same event id, so consumers can recognise a repeat.
        String eventId = UUID.nameUUIDFromBytes(("AlertCreated:" + alert.alertId() + ":" + alert.createdAt())
                .getBytes(StandardCharsets.UTF_8)).toString();
        String json = JSON.writeValueAsString(new EventEnvelope<>(eventId, alert.eventType(), alert.schemaVersion(),
                alert.createdAt(), PRODUCER, correlationId, alert));
        try {
            kafka.send(Topics.ALERTS_CREATED, alert.customerId(), json).get(20, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new KafkaException("Interrupted while announcing an alert", ex);
        } catch (Exception ex) {
            throw new KafkaException("Alert " + alert.alertId() + " was not announced", ex);
        }
    }
}
