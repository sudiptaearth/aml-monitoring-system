package com.fdaml.casemgmt.repository;

import com.fdaml.casemgmt.entity.CaseDecision;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CaseDecisionRepository extends JpaRepository<CaseDecision, Long> {
    List<CaseDecision> findByCaseRefOrderById(Long caseRef);
    boolean existsBySubmissionRef(Long submissionRef);
}
