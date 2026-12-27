package com.fdaml.reporting.repository;

import com.fdaml.reporting.entity.ReportHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportHistoryRepository extends JpaRepository<ReportHistory, Long> {
    List<ReportHistory> findByReportIdOrderByIdAsc(Long reportId);
}
