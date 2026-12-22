package com.fdaml.transaction.events;

import com.fdaml.transaction.service.TransactionStatusUpdater;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends {@code TransactionReceived} after the row is committed, so monitoring never sees an event for a
 * transaction that was rolled back. When the broker confirms, the status moves VALIDATED → MONITORING_PENDING.
 * If the broker is down the row stays VALIDATED (visible on the Transaction Explorer); Phase 6 adds an outbox
 * that re-sends those automatically.
 */
@Component
public class TransactionReceivedRelay {

    private static final Logger log = LoggerFactory.getLogger(TransactionReceivedRelay.class);

    private final TransactionEventPublisher publisher;
    private final TransactionStatusUpdater statusUpdater;

    public TransactionReceivedRelay(TransactionEventPublisher publisher, TransactionStatusUpdater statusUpdater) {
        this.publisher = publisher;
        this.statusUpdater = statusUpdater;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onStored(TransactionStored stored) {
        publisher.publish(stored.event(), stored.correlationId()).whenComplete((ok, ex) -> {
            if (ex != null) {
                log.warn("TransactionReceived for {} not delivered: {}", stored.event().transactionId(),
                        ex.getMessage());
            } else {
                statusUpdater.markMonitoringPending(stored.recordId());
            }
        });
    }
}
