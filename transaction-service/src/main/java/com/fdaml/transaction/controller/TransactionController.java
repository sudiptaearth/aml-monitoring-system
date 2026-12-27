package com.fdaml.transaction.controller;

import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.common.dto.MonitoringResultDto;
import com.fdaml.common.web.CorrelationId;
import com.fdaml.transaction.dto.IngestionErrorDto;
import com.fdaml.transaction.dto.PageResponse;
import com.fdaml.transaction.dto.TransactionCounts;
import com.fdaml.transaction.dto.TransactionDto;
import com.fdaml.transaction.dto.TransactionEventRequest;
import com.fdaml.transaction.dto.TransactionSearchCriteria;
import com.fdaml.transaction.rules.Violation;
import com.fdaml.transaction.service.IngestionOutcome;
import com.fdaml.transaction.service.MonitoringResultClient;
import com.fdaml.transaction.service.TransactionIngestionService;
import com.fdaml.transaction.service.TransactionQueryService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.stream.Collectors;
import org.slf4j.MDC;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Transaction API (§13): {@code POST /api/v1/transactions/events} to ingest, {@code GET /api/v1/transactions}
 * to search. Transactions are never edited or deleted through the API.
 */
@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {

    public static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    public static final String REPLAYED = "Idempotent-Replayed";

    private final TransactionIngestionService ingestion;
    private final TransactionQueryService queries;
    private final MonitoringResultClient monitoring;

    public TransactionController(TransactionIngestionService ingestion, TransactionQueryService queries,
                                 MonitoringResultClient monitoring) {
        this.ingestion = ingestion;
        this.queries = queries;
        this.monitoring = monitoring;
    }

    /** 201 when stored, 200 with {@code Idempotent-Replayed: true} for a retry, 400 when quarantined. */
    @PostMapping("/events")
    @PreAuthorize("hasAnyRole('TRANSACTION_INGESTION','COMPLIANCE_ADMIN')")
    public ResponseEntity<TransactionDto> ingest(
            @RequestHeader(name = IDEMPOTENCY_KEY, required = false) String idempotencyKey,
            @RequestBody TransactionEventRequest request) {
        IngestionOutcome outcome = ingestion.ingest(idempotencyKey, request, MDC.get(CorrelationId.MDC_KEY));
        return switch (outcome) {
            case IngestionOutcome.Created c -> ResponseEntity.status(HttpStatus.CREATED).body(c.transaction());
            case IngestionOutcome.Replayed r -> ResponseEntity.ok().header(REPLAYED, "true").body(r.transaction());
            case IngestionOutcome.Quarantined q -> throw new ApiException(ErrorCode.VALIDATION_FAILED,
                    "The event failed validation and was quarantined as " + q.errorId() + ": "
                            + q.violations().stream().map(Violation::toString).collect(Collectors.joining(", ")));
        };
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('AML_ANALYST','FRAUD_ANALYST','SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER')")
    public PageResponse<TransactionDto> search(
            @RequestParam(required = false) String customerId,
            @RequestParam(required = false) String transactionId,
            @RequestParam(required = false) String direction,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String monitoringOutcome,
            @RequestParam(required = false) String transactionType,
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) String currency,
            @RequestParam(required = false) BigDecimal amountMin,
            @RequestParam(required = false) BigDecimal amountMax,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort) {
        return queries.search(new TransactionSearchCriteria(customerId, transactionId, direction, status,
                monitoringOutcome, transactionType, channel, currency, amountMin, amountMax, dateFrom, dateTo), page,
                size, sort);
    }

    /** Quarantined events, newest first. Identifiers and failed checks only, never the raw payload. */
    @GetMapping("/ingestion-errors")
    @PreAuthorize("hasAnyRole('COMPLIANCE_ADMIN','COMPLIANCE_MANAGER')")
    public PageResponse<IngestionErrorDto> ingestionErrors(@RequestParam(defaultValue = "0") int page,
                                                           @RequestParam(defaultValue = "20") int size) {
        return queries.ingestionErrors(page, size);
    }

    /** Counts only, for the Overview of every role. */
    @GetMapping("/summary")
    @PreAuthorize("isAuthenticated()")
    public TransactionCounts summary() {
        return queries.counts();
    }

    @GetMapping("/{transactionId}")
    @PreAuthorize("hasAnyRole('AML_ANALYST','FRAUD_ANALYST','SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER')")
    public TransactionDto get(@PathVariable String transactionId) {
        return queries.get(transactionId);
    }

    @GetMapping("/{transactionId}/monitoring-results")
    @PreAuthorize("hasAnyRole('AML_ANALYST','FRAUD_ANALYST','SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER')")
    public MonitoringResultDto monitoringResults(@PathVariable String transactionId, @AuthenticationPrincipal Jwt jwt) {
        queries.get(transactionId);
        return monitoring.get(transactionId, jwt.getTokenValue());
    }
}
