package com.fdaml.reporting.service;

import com.fdaml.common.audit.Actor;
import com.fdaml.common.audit.AuditTrail;
import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.reporting.dto.ReportDto;
import com.fdaml.reporting.dto.ReportRequests;
import com.fdaml.reporting.entity.ComplianceReport;
import com.fdaml.reporting.entity.ReportHistory;
import com.fdaml.reporting.entity.ReportStatus;
import com.fdaml.reporting.entity.ReportType;
import com.fdaml.reporting.repository.ComplianceReportRepository;
import com.fdaml.reporting.repository.ReportHistoryRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {
    private static final EnumSet<ReportStatus> VISIBLE_TO_READERS = EnumSet.of(ReportStatus.APPROVED,
            ReportStatus.SUBMITTED, ReportStatus.ACKNOWLEDGED, ReportStatus.AMENDED);
    private final ComplianceReportRepository reports;
    private final ReportHistoryRepository history;
    private final CaseReferenceClient cases;
    private final ReportPdf pdf;
    private final AuditTrail audit;
    private final Clock clock;

    public ReportService(ComplianceReportRepository reports, ReportHistoryRepository history, CaseReferenceClient cases,
                         ReportPdf pdf, AuditTrail audit, Clock clock) {
        this.reports = reports;
        this.history = history;
        this.cases = cases;
        this.pdf = pdf;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<ReportDto> list(Actor actor, int page, int size) {
        var pageable = PageRequest.of(Math.max(0, page), Math.clamp(size, 1, 100),
                Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        Page<ComplianceReport> result = canWork(actor) ? reports.findAll(pageable)
                : reports.findByStatusIn(VISIBLE_TO_READERS, pageable);
        return result.map(report -> ReportDto.from(report, java.util.List.of()));
    }

    @Transactional(readOnly = true)
    public ReportDto get(Actor actor, String reportId) {
        return dto(findVisible(actor, reportId));
    }

    @Transactional(readOnly = true)
    public String exportCsv(Actor actor, String reportId) {
        ComplianceReport report = findExportable(actor, reportId);
        String result = "field,value\r\n"
                + csvRow("reportId", report.getReportId())
                + csvRow("type", report.getType().name())
                + csvRow("caseId", report.getCaseId())
                + csvRow("title", report.getTitle())
                + csvRow("narrative", report.getNarrative())
                + csvRow("status", report.getStatus().name())
                + csvRow("preparedBy", report.getPreparedBy())
                + csvRow("approvedBy", report.getApprovedBy())
                + csvRow("submissionReference", report.getSubmissionReference())
                + csvRow("acknowledgementReference", report.getAcknowledgementReference());
        audit.changed(actor, "REPORT_EXPORTED", "REPORT", reportId, "CSV");
        return result;
    }

    @Transactional(readOnly = true)
    public byte[] exportPdf(Actor actor, String reportId) throws IOException {
        ComplianceReport report = findExportable(actor, reportId);
        byte[] result = pdf.render(report);
        audit.changed(actor, "REPORT_EXPORTED", "REPORT", reportId, "PDF");
        return result;
    }

    private ComplianceReport findExportable(Actor actor, String reportId) {
        ComplianceReport report = findVisible(actor, reportId);
        if (!VISIBLE_TO_READERS.contains(report.getStatus())) {
            throw new ApiException(ErrorCode.CONFLICT, "Only approved reports may be exported");
        }
        return report;
    }

    private static String csvRow(String name, String value) {
        String text = value == null ? "" : value;
        String stripped = text.stripLeading();
        if ((!stripped.isEmpty() && "=+-@".indexOf(stripped.charAt(0)) >= 0)
                || (!text.isEmpty() && (text.charAt(0) == '\t' || text.charAt(0) == '\r' || text.charAt(0) == '\n'))) {
            text = "'" + text;
        }
        return "\"" + name + "\",\"" + text.replace("\"", "\"\"") + "\"\r\n";
    }

    @Transactional
    public ReportDto create(Actor actor, String token, String key, ReportRequests.Create request) {
        requireKey(key);
        String caseId = blankToNull(request.caseId());
        String title = request.title().trim();
        String narrative = request.narrative().trim();
        String requestHash = hash("CREATE", request.type().name(), caseId, title, narrative);
        var previous = reports.findByPreparedByAndIdempotencyKey(actor.userId(), key);
        if (previous.isPresent()) {
            ComplianceReport saved = previous.get();
            if (!saved.getRequestHash().equals(requestHash)) {
                throw new ApiException(ErrorCode.CONFLICT, "Idempotency key already used for a different request");
            }
            return dto(saved);
        }
        if ((request.type() == ReportType.INTERNAL_CASE_SUMMARY || request.type() == ReportType.REGULATORY)
                && caseId == null) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "A case is required for this report type");
        }
        requireClosedCase(caseId, token);
        Instant now = now();
        ComplianceReport report = reports.saveAndFlush(new ComplianceReport(newId(), request.type(), caseId, title,
                narrative, actor.userId(), actor.name(), key, requestHash, null, now));
        record(report, actor, "CREATED", null, null, now);
        return dto(report);
    }

    @Transactional
    public ReportDto edit(Actor actor, String reportId, ReportRequests.Edit request) {
        ComplianceReport report = findVisible(actor, reportId);
        requirePreparer(actor, report);
        requireVersion(report, request.version());
        requireStatus(report, ReportStatus.DRAFT, ReportStatus.RETURNED);
        ReportStatus before = report.getStatus();
        Instant now = now();
        report.edit(request.title().trim(), request.narrative().trim(), now);
        reports.flush();
        record(report, actor, "EDITED", before, null, now);
        return dto(report);
    }

    @Transactional
    public ReportDto transition(Actor actor, String token, String reportId, Action action,
                                Long version, String value) {
        ComplianceReport report = findVisible(actor, reportId);
        requireVersion(report, version);
        ReportStatus before = report.getStatus();
        switch (action) {
            case VALIDATE -> {
                requirePreparer(actor, report);
                requireStatus(report, ReportStatus.DRAFT);
                if (report.getNarrative().length() < 20) {
                    throw new ApiException(ErrorCode.VALIDATION_FAILED, "Narrative must contain at least 20 characters");
                }
                requireClosedCase(report.getCaseId(), token);
                report.move(ReportStatus.VALIDATED, now());
            }
            case SUBMIT_REVIEW -> {
                requirePreparer(actor, report);
                requireStatus(report, ReportStatus.VALIDATED);
                requireClosedCase(report.getCaseId(), token);
                report.move(ReportStatus.PENDING_APPROVAL, now());
            }
            case APPROVE, RETURN -> {
                requireManager(actor, report);
                requireStatus(report, ReportStatus.PENDING_APPROVAL);
                if (actor.userId().equals(report.getPreparedBy())) {
                    audit.denied(actor, "REPORT_" + action, "REPORT", reportId);
                    throw new ApiException(ErrorCode.FORBIDDEN, "The preparer cannot review their own report");
                }
                if (action == Action.RETURN && (value == null || value.trim().length() < 10)) {
                    throw new ApiException(ErrorCode.VALIDATION_FAILED, "A reason of at least 10 characters is required");
                }
                requireClosedCase(report.getCaseId(), token);
                if (action == Action.APPROVE) {
                    report.approve(actor.userId());
                    report.move(ReportStatus.APPROVED, now());
                } else {
                    report.move(ReportStatus.RETURNED, now());
                }
            }
            case SUBMIT -> {
                requireManager(actor, report);
                requireStatus(report, ReportStatus.APPROVED);
                requireReference(value);
                requireClosedCase(report.getCaseId(), token);
                report.submit(value.trim());
                report.move(ReportStatus.SUBMITTED, now());
            }
            case ACKNOWLEDGE -> {
                requireManager(actor, report);
                requireStatus(report, ReportStatus.SUBMITTED);
                requireReference(value);
                report.acknowledge(value.trim());
                report.move(ReportStatus.ACKNOWLEDGED, now());
            }
        }
        reports.flush();
        record(report, actor, action.name(), before, action == Action.RETURN ? value.trim() : null, now());
        return dto(report);
    }

    @Transactional
    public ReportDto amend(Actor actor, String token, String reportId, long version, String key) {
        requireKey(key);
        String requestHash = hash("AMEND", reportId, Long.toString(version));
        var previous = reports.findByPreparedByAndIdempotencyKey(actor.userId(), key);
        if (previous.isPresent()) {
            if (!previous.get().getRequestHash().equals(requestHash)) {
                throw new ApiException(ErrorCode.CONFLICT, "Idempotency key already used for a different request");
            }
            return dto(previous.get());
        }
        ComplianceReport original = findVisible(actor, reportId);
        requireVersion(original, version);
        requireStatus(original, ReportStatus.ACKNOWLEDGED);
        requireClosedCase(original.getCaseId(), token);
        Instant now = now();
        ComplianceReport amendment = reports.saveAndFlush(new ComplianceReport(newId(), original.getType(),
                original.getCaseId(), original.getTitle(), original.getNarrative(), actor.userId(), actor.name(),
                key, requestHash, original.getReportId(), now));
        original.move(ReportStatus.AMENDED, now);
        reports.flush();
        record(original, actor, "AMENDED", ReportStatus.ACKNOWLEDGED, null, now);
        record(amendment, actor, "AMENDMENT_CREATED", null, null, now);
        return dto(amendment);
    }

    private ComplianceReport findVisible(Actor actor, String id) {
        ComplianceReport report = reports.findByReportId(id).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        if (!canWork(actor) && !VISIBLE_TO_READERS.contains(report.getStatus())) {
            throw new ApiException(ErrorCode.NOT_FOUND);
        }
        return report;
    }

    private static boolean canWork(Actor actor) {
        return actor.hasAnyRole("SENIOR_INVESTIGATOR", "COMPLIANCE_MANAGER");
    }

    private void requirePreparer(Actor actor, ComplianceReport report) {
        if (!actor.userId().equals(report.getPreparedBy())) {
            audit.denied(actor, "REPORT_EDIT", "REPORT", report.getReportId());
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
    }

    private void requireManager(Actor actor, ComplianceReport report) {
        if (!actor.hasAnyRole("COMPLIANCE_MANAGER")) {
            audit.denied(actor, "REPORT_REVIEW", "REPORT", report.getReportId());
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
    }

    private static void requireVersion(ComplianceReport report, Long version) {
        if (version == null || version != report.getVersion()) {
            throw new ApiException(ErrorCode.CONFLICT, "Report has changed; reload it");
        }
    }

    private static void requireStatus(ComplianceReport report, ReportStatus... statuses) {
        if (!java.util.List.of(statuses).contains(report.getStatus())) {
            throw new ApiException(ErrorCode.CONFLICT, "Report is not in the required state");
        }
    }

    private static void requireKey(String key) {
        if (key == null || !key.matches("[!-~]{1,80}")) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "An Idempotency-Key of 1–80 visible characters is required");
        }
    }

    private static void requireReference(String reference) {
        if (reference == null || reference.isBlank() || reference.trim().length() > 120) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "A reference is required");
        }
    }

    private void requireClosedCase(String caseId, String token) {
        if (caseId != null) cases.requireClosed(caseId, token);
    }

    private void record(ComplianceReport report, Actor actor, String action, ReportStatus before, String reason,
                        Instant now) {
        history.save(new ReportHistory(report, action, before, report.getStatus(), actor.userId(), actor.name(),
                reason, now));
        audit.changed(actor, "REPORT_" + action, "REPORT", report.getReportId(), null);
    }

    private ReportDto dto(ComplianceReport report) {
        return ReportDto.from(report, history.findByReportIdOrderByIdAsc(report.getId()));
    }

    private Instant now() { return clock.instant().truncatedTo(ChronoUnit.MICROS); }
    private static String newId() { return "RPT-" + UUID.randomUUID(); }
    private static String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    private static String hash(String... values) {
        StringBuilder input = new StringBuilder();
        for (String value : values) {
            input.append(value == null ? -1 : value.length()).append(':');
            if (value != null) input.append(value);
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(input.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    public enum Action { VALIDATE, SUBMIT_REVIEW, APPROVE, RETURN, SUBMIT, ACKNOWLEDGE }
}
