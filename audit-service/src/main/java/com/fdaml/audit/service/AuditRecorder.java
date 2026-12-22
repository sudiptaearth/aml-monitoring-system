package com.fdaml.audit.service;

import com.fdaml.audit.entity.AuditEventRecord;
import com.fdaml.audit.repository.AuditEventRepository;
import com.fdaml.common.events.AuditEventV1;
import com.fdaml.common.events.EventEnvelope;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Appends audit events to the hash chain. Idempotent on the envelope's eventId, so replaying the topic never
 * duplicates a record (§18 replay). A lock keeps appends in one order within this instance; the single-thread
 * Kafka listener keeps it in one order overall.
 */
@Service
public class AuditRecorder {

    private static final Logger log = LoggerFactory.getLogger(AuditRecorder.class);

    private final AuditEventRepository repository;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final ReentrantLock appendLock = new ReentrantLock();

    public AuditRecorder(AuditEventRepository repository, TransactionTemplate tx, Clock clock) {
        this.repository = repository;
        this.tx = tx;
        this.clock = clock;
    }

    /** Returns true if stored, false if this event was already recorded. */
    public boolean record(EventEnvelope<AuditEventV1> envelope) {
        AuditEventV1 e = envelope.payload();
        if (e.actorId() == null || e.action() == null || e.outcome() == null) {
            throw new IllegalArgumentException("Audit event is missing actorId, action or outcome");
        }
        appendLock.lock();
        try {
            Boolean stored = tx.execute(status -> {
                if (repository.existsBySourceEventId(envelope.eventId())) {
                    return false;
                }
                String previous = repository.findTopByOrderByIdDesc()
                        .map(AuditEventRecord::getRecordHash).orElse(AuditHasher.GENESIS);
                String auditEventId = "AUD-" + UUID.randomUUID();
                // Truncate to the column precision (microseconds) so the stored value re-hashes identically.
                Instant eventTime = (e.timestamp() != null ? e.timestamp() : envelope.occurredAt())
                        .truncatedTo(ChronoUnit.MICROS);
                String correlationId = e.correlationId() != null ? e.correlationId() : envelope.correlationId();
                String hash = AuditHasher.hash(previous, auditEventId, e.actorId(), e.actorRole(), e.action(),
                        e.entityType(), e.entityId(), e.outcome(), e.reasonCode(), correlationId, eventTime);
                repository.save(new AuditEventRecord(auditEventId, envelope.eventId(), envelope.producer(),
                        e.actorId(), e.actorRole(), e.action(), e.entityType(), e.entityId(), e.outcome(),
                        e.reasonCode(), correlationId, eventTime, clock.instant().truncatedTo(ChronoUnit.MICROS), previous, hash));
                return true;
            });
            if (Boolean.FALSE.equals(stored)) {
                log.debug("Duplicate audit event {} ignored", envelope.eventId());
            }
            return Boolean.TRUE.equals(stored);
        } finally {
            appendLock.unlock();
        }
    }
}
