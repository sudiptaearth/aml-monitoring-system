package com.fdaml.monitoring.events;

import com.fdaml.common.events.EventEnvelope;
import com.fdaml.common.events.RuleMatchedV1;
import com.fdaml.common.events.Topics;
import com.fdaml.common.events.TransactionReceivedV1;
import com.fdaml.common.web.CorrelationId;
import com.fdaml.monitoring.service.TransactionMonitor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Evaluates every received transaction, then sends its matches. If sending fails the message is redelivered: the
 * transaction is recognised, not evaluated twice, and only the unsent matches go out.
 */
@Component
@ConditionalOnProperty(prefix = "fdaml.monitoring", name = "kafka-enabled", havingValue = "true", matchIfMissing = true)
public class TransactionReceivedConsumer {

    private static final Logger log = LoggerFactory.getLogger(TransactionReceivedConsumer.class);
    private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
    private static final TypeReference<EventEnvelope<TransactionReceivedV1>> TYPE = new TypeReference<>() {
    };

    private final TransactionMonitor monitor;
    private final RuleMatchPublisher publisher;

    public TransactionReceivedConsumer(TransactionMonitor monitor, RuleMatchPublisher publisher) {
        this.monitor = monitor;
        this.publisher = publisher;
    }

    @KafkaListener(topics = Topics.TRANSACTIONS_RECEIVED)
    public void onMessage(String json) {
        EventEnvelope<TransactionReceivedV1> envelope;
        try {
            envelope = JSON.readValue(json, TYPE);
        } catch (RuntimeException ex) {
            // Skipped and logged without the payload. Phase 6 routes these to a dead-letter topic.
            log.error("Skipping unreadable transaction message: {}", ex.getClass().getSimpleName());
            return;
        }
        if (!TransactionReceivedV1.TYPE.equals(envelope.eventType()) || envelope.schemaVersion() != 1) {
            log.error("Skipping message with unsupported type {} v{}", envelope.eventType(), envelope.schemaVersion());
            return;
        }
        MDC.put(CorrelationId.MDC_KEY, envelope.correlationId());
        try {
            monitor.evaluate(envelope.payload(), envelope.correlationId());
            for (RuleMatchedV1 match : monitor.unpublishedMatches(envelope.payload().transactionId())) {
                publisher.publish(match, envelope.correlationId());
                monitor.markPublished(envelope.payload().transactionId(), match.matchId());
            }
        } finally {
            MDC.remove(CorrelationId.MDC_KEY);
        }
    }
}
