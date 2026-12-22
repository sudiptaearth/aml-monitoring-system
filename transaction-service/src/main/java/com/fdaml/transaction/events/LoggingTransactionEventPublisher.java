package com.fdaml.transaction.events;

import com.fdaml.common.events.TransactionReceivedV1;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Used when Kafka is switched off ({@code fdaml.transactions.kafka-enabled=false}), e.g. in tests. */
@Component
@ConditionalOnProperty(prefix = "fdaml.transactions", name = "kafka-enabled", havingValue = "false")
public class LoggingTransactionEventPublisher implements TransactionEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(LoggingTransactionEventPublisher.class);

    @Override
    public CompletableFuture<Void> publish(TransactionReceivedV1 event, String correlationId) {
        log.info("TransactionReceived (not sent, Kafka disabled): {}", event.transactionId());
        return CompletableFuture.completedFuture(null);
    }
}
