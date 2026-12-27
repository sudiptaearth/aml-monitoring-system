package com.fdaml.casemgmt.service;

import com.fdaml.casemgmt.entity.EvidenceAccessLog;
import com.fdaml.casemgmt.repository.EvidenceAccessLogRepository;
import com.fdaml.casemgmt.security.Actor;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EvidenceAccessRecorder {
    private final EvidenceAccessLogRepository logs;
    private final Clock clock;

    public EvidenceAccessRecorder(EvidenceAccessLogRepository logs, Clock clock) {
        this.logs = logs;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(Actor actor, String caseId, Long documentId, Integer version, String action, String outcome) {
        logs.saveAndFlush(new EvidenceAccessLog(caseId, documentId, version, actor.userId(), action, outcome,
                clock.instant()));
    }
}
