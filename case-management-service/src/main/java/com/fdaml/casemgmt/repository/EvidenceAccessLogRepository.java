package com.fdaml.casemgmt.repository;

import com.fdaml.casemgmt.entity.EvidenceAccessLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvidenceAccessLogRepository extends JpaRepository<EvidenceAccessLog, Long> {
}
