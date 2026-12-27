package com.fdaml.monitoring.repository;

import com.fdaml.monitoring.entity.MonitoringResult;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface MonitoringResultRepository extends JpaRepository<MonitoringResult, Long> {

    long countByOutcome(String outcome);

    Optional<MonitoringResult> findByTransactionId(String transactionId);

    List<MonitoringResult> findFirst500ByAnnouncedAtIsNullOrderById();

    @Transactional
    @Modifying
    @Query("update MonitoringResult r set r.announcedAt = :at where r.id in :ids")
    void markAnnounced(Collection<Long> ids, Instant at);
}
