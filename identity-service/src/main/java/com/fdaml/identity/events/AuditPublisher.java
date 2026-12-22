package com.fdaml.identity.events;

import com.fdaml.common.events.AuditEventV1;

/** Sends audit events (§10) to the audit service. Implementations must never throw into the caller's flow. */
public interface AuditPublisher {

    void publish(AuditEventV1 event);
}
