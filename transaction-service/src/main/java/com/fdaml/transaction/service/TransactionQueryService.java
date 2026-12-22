package com.fdaml.transaction.service;

import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.transaction.dto.IngestionErrorDto;
import com.fdaml.transaction.dto.PageResponse;
import com.fdaml.transaction.dto.TransactionCounts;
import com.fdaml.transaction.dto.TransactionDto;
import com.fdaml.transaction.dto.TransactionSearchCriteria;
import com.fdaml.transaction.entity.ProcessingStatus;
import com.fdaml.transaction.entity.TransactionRecord;
import com.fdaml.transaction.repository.IngestionErrorRepository;
import com.fdaml.transaction.repository.TransactionRepository;
import jakarta.persistence.criteria.Predicate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransactionQueryService {

    /** API sort names to entity fields; anything else falls back to newest first. */
    private static final Map<String, String> SORTABLE = Map.of(
            "transactionTimestamp", "eventTime", "amount", "amount", "customerId", "customerId",
            "processingStatus", "processingStatus", "ingestedAt", "ingestionTime");
    private static final int MAX_PAGE_SIZE = 100;

    private final TransactionRepository transactions;
    private final IngestionErrorRepository errors;

    public TransactionQueryService(TransactionRepository transactions, IngestionErrorRepository errors) {
        this.transactions = transactions;
        this.errors = errors;
    }

    @Transactional(readOnly = true)
    public PageResponse<TransactionDto> search(TransactionSearchCriteria c, int page, int size, String sortParam) {
        if (c.amountMin() != null && c.amountMax() != null && c.amountMin().compareTo(c.amountMax()) > 0) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "amountMin must not be greater than amountMax");
        }
        if (c.dateFrom() != null && c.dateTo() != null && c.dateFrom().isAfter(c.dateTo())) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "dateFrom must not be after dateTo");
        }
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), sort(sortParam));
        Specification<TransactionRecord> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (notBlank(c.customerId())) {
                p.add(cb.equal(root.get("customerId"), c.customerId().trim()));
            }
            if (notBlank(c.transactionId())) {
                p.add(cb.equal(root.get("transactionId"), c.transactionId().trim()));
            }
            if (notBlank(c.direction())) {
                p.add(cb.equal(root.get("direction"), upper(c.direction())));
            }
            if (notBlank(c.status())) {
                p.add(cb.equal(root.get("processingStatus"), status(c.status())));
            }
            if (notBlank(c.monitoringOutcome())) {
                p.add(cb.equal(root.get("monitoringOutcome"), upper(c.monitoringOutcome())));
            }
            if (notBlank(c.transactionType())) {
                p.add(cb.equal(root.get("transactionType"), upper(c.transactionType())));
            }
            if (notBlank(c.channel())) {
                p.add(cb.equal(root.get("channel"), upper(c.channel())));
            }
            if (notBlank(c.currency())) {
                p.add(cb.equal(root.get("currency"), upper(c.currency())));
            }
            if (c.amountMin() != null) {
                p.add(cb.greaterThanOrEqualTo(root.get("amount"), c.amountMin()));
            }
            if (c.amountMax() != null) {
                p.add(cb.lessThanOrEqualTo(root.get("amount"), c.amountMax()));
            }
            if (c.dateFrom() != null) {
                p.add(cb.greaterThanOrEqualTo(root.get("eventTime"),
                        c.dateFrom().atStartOfDay().toInstant(ZoneOffset.UTC)));
            }
            if (c.dateTo() != null) {
                p.add(cb.lessThan(root.get("eventTime"),
                        c.dateTo().plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC)));
            }
            return cb.and(p.toArray(Predicate[]::new));
        };
        return PageResponse.of(transactions.findAll(spec, pageable).map(TransactionDto::from));
    }

    @Transactional(readOnly = true)
    public TransactionCounts counts() {
        long total = transactions.count();
        long monitored = transactions.countByProcessingStatus(ProcessingStatus.MONITORED);
        return new TransactionCounts(total, monitored, transactions.countByMonitoringOutcome("MATCHED"),
                total - monitored, errors.count());
    }

    @Transactional(readOnly = true)
    public TransactionDto get(String transactionId) {
        return transactions.findByTransactionId(transactionId).map(TransactionDto::from)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public PageResponse<IngestionErrorDto> ingestionErrors(int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(Sort.Order.desc("receivedAt"), Sort.Order.desc("id")));
        return PageResponse.of(errors.findAll(pageable).map(IngestionErrorDto::from));
    }

    private static ProcessingStatus status(String value) {
        try {
            return ProcessingStatus.valueOf(upper(value));
        } catch (IllegalArgumentException ex) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED,
                    "status must be one of " + Arrays.toString(ProcessingStatus.values()));
        }
    }

    private static Sort sort(String sortParam) {
        Sort fallback = Sort.by(Sort.Order.desc("eventTime"), Sort.Order.desc("id"));
        if (sortParam == null || sortParam.isBlank()) {
            return fallback;
        }
        String[] parts = sortParam.split(",");
        String field = SORTABLE.get(parts[0].trim());
        if (field == null) {
            return fallback;
        }
        boolean asc = parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim());
        return Sort.by(asc ? Sort.Order.asc(field) : Sort.Order.desc(field), Sort.Order.desc("id"));
    }

    private static String upper(String s) {
        return s.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
