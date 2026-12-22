package com.fdaml.transaction.repository;

import com.fdaml.transaction.entity.ProcessingStatus;
import com.fdaml.transaction.entity.TransactionRecord;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransactionRepository extends JpaRepository<TransactionRecord, Long>,
        JpaSpecificationExecutor<TransactionRecord> {

    Optional<TransactionRecord> findByTransactionId(String transactionId);

    Optional<TransactionRecord> findBySourceEventId(String sourceEventId);

    boolean existsBySourceEventId(String sourceEventId);

    boolean existsByTransactionId(String transactionId);

    /** Moves a transaction forward only from the expected status, so a late callback never moves it back. */
    @Modifying(clearAutomatically = true)
    @Query("""
            update TransactionRecord t set t.processingStatus = :to, t.statusUpdatedAt = :at, t.version = t.version + 1
            where t.id = :id and t.processingStatus = :from""")
    int advanceStatus(@Param("id") Long id, @Param("from") ProcessingStatus from, @Param("to") ProcessingStatus to,
                      @Param("at") Instant at);

    /** The result can arrive before the broker's confirmation of the event it answers, so any earlier status will do. */
    @Modifying(clearAutomatically = true)
    @Query("""
            update TransactionRecord t set t.processingStatus = :monitored, t.monitoringOutcome = :outcome,
            t.statusUpdatedAt = :at, t.version = t.version + 1
            where t.transactionId = :transactionId and t.processingStatus <> :monitored""")
    int markMonitored(@Param("transactionId") String transactionId, @Param("outcome") String outcome,
                      @Param("monitored") ProcessingStatus monitored, @Param("at") Instant at);

    long countByProcessingStatus(ProcessingStatus status);

    long countByMonitoringOutcome(String outcome);
}
