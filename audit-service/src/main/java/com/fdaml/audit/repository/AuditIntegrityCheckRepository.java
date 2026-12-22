package com.fdaml.audit.repository;

import com.fdaml.audit.entity.AuditIntegrityCheck;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditIntegrityCheckRepository extends JpaRepository<AuditIntegrityCheck, Long> {
}
