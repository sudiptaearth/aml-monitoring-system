package com.fdaml.casemgmt.repository;

import com.fdaml.casemgmt.entity.CaseStatusChange;
import com.fdaml.casemgmt.entity.CaseStatus;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CaseStatusChangeRepository extends JpaRepository<CaseStatusChange, Long> {

    List<CaseStatusChange> findByCaseRefOrderById(Long caseRef);

    long countByToStatusAndChangedAtGreaterThanEqualAndChangedAtLessThan(CaseStatus status, Instant from, Instant to);
}
