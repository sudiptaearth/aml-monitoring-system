package com.fdaml.common.events;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Versioned wrapper for every domain event published to Kafka.
 *
 * <p>{@code eventType} plus {@code schemaVersion} (for example {@code TransactionReceived} v1) select the
 * payload schema. Consumers must ignore unknown fields and reject unknown major versions, which keeps
 * replay safe as schemas evolve. {@code eventId} is the idempotency key for consumers.
 */
public record EventEnvelope<T>(
        String eventId,
        String eventType,
        int schemaVersion,
        Instant occurredAt,
        String producer,
        String correlationId,
        T payload) {

    public EventEnvelope {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(producer, "producer");
        Objects.requireNonNull(payload, "payload");
        if (schemaVersion < 1) {
            throw new IllegalArgumentException("schemaVersion must be >= 1");
        }
    }

    public static <T extends DomainEvent> EventEnvelope<T> wrap(T payload, String producer, String correlationId) {
        return new EventEnvelope<>(UUID.randomUUID().toString(), payload.eventType(), payload.schemaVersion(),
                Instant.now(), producer, correlationId, payload);
    }
}
