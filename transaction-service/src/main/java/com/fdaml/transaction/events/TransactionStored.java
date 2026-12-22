package com.fdaml.transaction.events;

import com.fdaml.common.events.TransactionReceivedV1;

/** In-process signal raised inside the ingest transaction; published to Kafka only after the commit succeeds. */
public record TransactionStored(Long recordId, TransactionReceivedV1 event, String correlationId) {
}
