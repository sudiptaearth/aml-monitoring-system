package com.fdaml.transaction.events;

import com.fdaml.common.events.TransactionReceivedV1;
import java.util.concurrent.CompletableFuture;

/** Sends {@code TransactionReceived} v1 for the monitoring service. The future completes once the broker has it. */
public interface TransactionEventPublisher {

    CompletableFuture<Void> publish(TransactionReceivedV1 event, String correlationId);
}
