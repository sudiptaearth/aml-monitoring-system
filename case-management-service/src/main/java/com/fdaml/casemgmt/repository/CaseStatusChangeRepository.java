package com.fdaml.casemgmt.repository;

import com.fdaml.casemgmt.entity.CaseStatusChange;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CaseStatusChangeRepository extends JpaRepository<CaseStatusChange, Long> {

    List<CaseStatusChange> findByCaseRefOrderById(Long caseRef);
}
