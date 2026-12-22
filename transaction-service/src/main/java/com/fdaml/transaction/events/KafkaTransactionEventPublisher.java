package com.fdaml.transaction.events;

import com.fdaml.common.events.EventEnvelope;
import com.fdaml.common.events.Topics;
import com.fdaml.common.events.TransactionReceivedV1;
import java.util.concurrent.CompletableFuture;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publishes to {@link Topics#TRANSACTIONS_RECEIVED} as a JSON {@link EventEnvelope}, keyed by customer id so that
 * one customer's transactions stay in order on one partition (needed by the time-window rules in Phase 3).
 */
@Component
@ConditionalOnProperty(prefix = "fdaml.transactions", name = "kafka-enabled", havingValue = "true",
        matchIfMissing = true)
public class KafkaTransactionEventPublisher implements TransactionEventPublisher {

    private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules().build();
    static final String PRODUCER = "transaction-service";

    private final KafkaTemplate<String, String> kafka;

    public KafkaTransactionEventPublisher(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    @Override
    public CompletableFuture<Void> publish(TransactionReceivedV1 event, String correlationId) {
        try {
            String json = JSON.writeValueAsString(EventEnvelope.wrap(event, PRODUCER, correlationId));
            return kafka.send(Topics.TRANSACTIONS_RECEIVED, event.customerId(), json).thenApply(r -> null);
        } catch (RuntimeException ex) {
            return CompletableFuture.failedFuture(ex);
        }
    }
}
