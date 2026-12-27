package com.fdaml.reporting.repository;

import com.fdaml.reporting.entity.ComplianceReport;
import com.fdaml.reporting.entity.ReportStatus;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplianceReportRepository extends JpaRepository<ComplianceReport, Long> {
    Optional<ComplianceReport> findByReportId(String reportId);
    Optional<ComplianceReport> findByPreparedByAndIdempotencyKey(String preparedBy, String idempotencyKey);
    Page<ComplianceReport> findByStatusIn(Collection<ReportStatus> statuses, Pageable pageable);
}
