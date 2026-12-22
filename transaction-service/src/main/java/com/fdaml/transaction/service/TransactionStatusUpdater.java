package com.fdaml.transaction.service;

import com.fdaml.transaction.entity.ProcessingStatus;
import com.fdaml.transaction.repository.TransactionRepository;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Status changes in their own transaction; called from broker callbacks and consumers after the ingest has committed. */
@Service
public class TransactionStatusUpdater {

    private final TransactionRepository repository;
    private final Clock clock;

    public TransactionStatusUpdater(TransactionRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markMonitoringPending(Long id) {
        repository.advanceStatus(id, ProcessingStatus.VALIDATED, ProcessingStatus.MONITORING_PENDING, clock.instant());
    }

    @Transactional
    public void markMonitored(String transactionId, String outcome) {
        repository.markMonitored(transactionId, outcome, ProcessingStatus.MONITORED, clock.instant());
    }
}
