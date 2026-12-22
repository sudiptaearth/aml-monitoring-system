package com.fdaml.casemgmt.repository;

import com.fdaml.casemgmt.entity.CaseAssignment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CaseAssignmentRepository extends JpaRepository<CaseAssignment, Long> {

    List<CaseAssignment> findByCaseRefOrderById(Long caseRef);
}
