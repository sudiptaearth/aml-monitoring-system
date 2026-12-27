package com.fdaml.casemgmt.repository;

import com.fdaml.casemgmt.entity.CaseEvidence;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CaseEvidenceRepository extends JpaRepository<CaseEvidence, Long> {
    List<CaseEvidence> findByCaseRefOrderById(Long caseRef);
}
