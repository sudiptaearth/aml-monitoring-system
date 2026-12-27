package com.fdaml.reporting.dto;

import com.fdaml.reporting.entity.ComplianceReport;
import com.fdaml.reporting.entity.ReportHistory;
import com.fdaml.reporting.entity.ReportStatus;
import com.fdaml.reporting.entity.ReportType;
import java.time.Instant;
import java.util.List;

public record ReportDto(String reportId, ReportType type, String caseId, String title, String narrative,
                        ReportStatus status, String preparedBy, String preparedByName, String approvedBy,
                        String submissionReference, String acknowledgementReference, String previousReportId,
                        Instant createdAt, Instant updatedAt, long version, List<History> history) {
    public static ReportDto from(ComplianceReport report, List<ReportHistory> history) {
        return new ReportDto(report.getReportId(), report.getType(), report.getCaseId(), report.getTitle(),
                report.getNarrative(), report.getStatus(), report.getPreparedBy(), report.getPreparedByName(),
                report.getApprovedBy(), report.getSubmissionReference(), report.getAcknowledgementReference(),
                report.getPreviousReportId(), report.getCreatedAt(), report.getUpdatedAt(), report.getVersion(),
                history.stream().map(History::from).toList());
    }

    public record History(String action, ReportStatus fromStatus, ReportStatus toStatus, String actorId,
                          String actorName, String reason, Instant occurredAt) {
        static History from(ReportHistory h) {
            return new History(h.getAction(), h.getFromStatus(), h.getToStatus(), h.getActorId(), h.getActorName(),
                    h.getReason(), h.getOccurredAt());
        }
    }
}
