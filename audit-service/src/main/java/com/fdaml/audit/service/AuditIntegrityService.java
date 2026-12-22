package com.fdaml.audit.service;

import com.fdaml.audit.entity.AuditEventRecord;
import com.fdaml.audit.entity.AuditIntegrityCheck;
import com.fdaml.audit.repository.AuditEventRepository;
import com.fdaml.audit.repository.AuditIntegrityCheckRepository;
import java.time.Clock;
import java.util.Iterator;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Walks the whole chain and recomputes every hash; any edited, removed or reordered row breaks it. */
@Service
public class AuditIntegrityService {

    private final AuditEventRepository events;
    private final AuditIntegrityCheckRepository checks;
    private final Clock clock;

    public AuditIntegrityService(AuditEventRepository events, AuditIntegrityCheckRepository checks, Clock clock) {
        this.events = events;
        this.checks = checks;
        this.clock = clock;
    }

    @Transactional
    public AuditIntegrityCheck verify(String checkedBy) {
        long count = 0;
        String expectedPrevious = AuditHasher.GENESIS;
        String firstInvalid = null;
        try (Stream<AuditEventRecord> stream = events.streamAllInChainOrder()) {
            Iterator<AuditEventRecord> it = stream.iterator();
            while (it.hasNext()) {
                AuditEventRecord r = it.next();
                count++;
                String recomputed = AuditHasher.hash(r.getPreviousHash(), r.getAuditEventId(), r.getActorId(),
                        r.getActorRole(), r.getAction(), r.getEntityType(), r.getEntityId(), r.getOutcome(),
                        r.getReasonCode(), r.getCorrelationId(), r.getEventTime());
                if (firstInvalid == null
                        && (!r.getPreviousHash().equals(expectedPrevious) || !recomputed.equals(r.getRecordHash()))) {
                    firstInvalid = r.getAuditEventId();
                }
                expectedPrevious = r.getRecordHash();
            }
        }
        return checks.save(new AuditIntegrityCheck(clock.instant(), checkedBy, count, firstInvalid == null,
                firstInvalid));
    }
}
