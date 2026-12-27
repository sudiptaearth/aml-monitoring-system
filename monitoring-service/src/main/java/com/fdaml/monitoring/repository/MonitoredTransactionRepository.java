package com.fdaml.monitoring.repository;

import com.fdaml.monitoring.entity.MonitoredTransaction;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MonitoredTransactionRepository extends JpaRepository<MonitoredTransaction, Long> {

    boolean existsByTransactionId(String transactionId);

    List<MonitoredTransaction> findByTransactionIdIn(Collection<String> transactionIds);

    List<MonitoredTransaction> findByCustomerIdAndEventTimeBetweenOrderByEventTimeAscIdAsc(
            String customerId, Instant from, Instant to);

    List<MonitoredTransaction> findByEventTimeGreaterThanEqualAndEventTimeLessThanOrderByEventTimeAscIdAsc(
            Instant from, Instant to, Pageable pageable);

    List<MonitoredTransaction> findByCustomerIdAndEventTimeBetweenOrderByEventTimeAscIdAsc(
            String customerId, Instant from, Instant to, Pageable pageable);
}
