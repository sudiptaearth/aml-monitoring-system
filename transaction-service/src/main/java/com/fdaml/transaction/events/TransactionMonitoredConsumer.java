package com.fdaml.transaction.events;

import com.fdaml.common.events.EventEnvelope;
import com.fdaml.common.events.Topics;
import com.fdaml.common.events.TransactionMonitoredV1;
import com.fdaml.transaction.service.TransactionStatusUpdater;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Moves a transaction to MONITORED once the monitoring service has checked it. Safe to receive twice. */
@Component
@ConditionalOnProperty(prefix = "fdaml.transactions", name = "kafka-enabled", havingValue = "true",
        matchIfMissing = true)
public class TransactionMonitoredConsumer {

    private static final Logger log = LoggerFactory.getLogger(TransactionMonitoredConsumer.class);
    private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
    private static final TypeReference<EventEnvelope<TransactionMonitoredV1>> TYPE = new TypeReference<>() {
    };

    private final TransactionStatusUpdater statusUpdater;

    public TransactionMonitoredConsumer(TransactionStatusUpdater statusUpdater) {
        this.statusUpdater = statusUpdater;
    }

    @KafkaListener(topics = Topics.TRANSACTIONS_MONITORED)
    public void onMessage(String json) {
        EventEnvelope<TransactionMonitoredV1> envelope;
        try {
            envelope = JSON.readValue(json, TYPE);
        } catch (RuntimeException ex) {
            log.error("Skipping unreadable monitoring result: {}", ex.getClass().getSimpleName());
            return;
        }
        if (!TransactionMonitoredV1.TYPE.equals(envelope.eventType()) || envelope.schemaVersion() != 1) {
            log.error("Skipping message with unsupported type {} v{}", envelope.eventType(), envelope.schemaVersion());
            return;
        }
        statusUpdater.markMonitored(envelope.payload().transactionId(), envelope.payload().outcome());
    }
}
