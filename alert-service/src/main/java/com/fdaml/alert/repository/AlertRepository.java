package com.fdaml.alert.repository;

import com.fdaml.alert.entity.Alert;
import com.fdaml.alert.entity.AlertStatus;
import com.fdaml.alert.entity.Severity;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface AlertRepository extends JpaRepository<Alert, Long>, JpaSpecificationExecutor<Alert> {

    List<Alert> findByCaseId(String caseId);

    @Query("select a.status as status, a.severity as severity, count(a) as total from Alert a group by a.status, a.severity")
    List<StatusCount> countByStatusAndSeverity();

    long countByStatusInAndAssigneeIsNull(Collection<AlertStatus> statuses);

    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(Instant from, Instant to);

    interface StatusCount {
        AlertStatus getStatus();

        Severity getSeverity();

        long getTotal();
    }

    /** Alerts for the same customer and rule version whose activity overlaps the period, newest first. */
    @Query("""
            select a from Alert a where a.customerId = :customerId and a.ruleCode = :ruleCode
            and a.ruleVersion = :ruleVersion and a.status in :statuses
            and a.lastActivityAt >= :from and a.firstActivityAt <= :to order by a.id desc""")
    List<Alert> findJoinable(String customerId, String ruleCode, int ruleVersion, Collection<AlertStatus> statuses,
                             Instant from, Instant to);
}
