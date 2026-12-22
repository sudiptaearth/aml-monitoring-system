package com.fdaml.common.events;

/** Marker for event payloads. Each payload names its type and schema version. */
public interface DomainEvent {

    String eventType();

    int schemaVersion();
}
