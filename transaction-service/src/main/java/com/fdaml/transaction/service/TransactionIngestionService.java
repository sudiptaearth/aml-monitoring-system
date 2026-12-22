package com.fdaml.transaction.service;

import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.common.events.TransactionReceivedV1;
import com.fdaml.transaction.dto.TransactionDto;
import com.fdaml.transaction.dto.TransactionEventRequest;
import com.fdaml.transaction.entity.IdempotencyRecord;
import com.fdaml.transaction.entity.IngestionError;
import com.fdaml.transaction.entity.ProcessingStatus;
import com.fdaml.transaction.entity.TransactionRecord;
import com.fdaml.transaction.events.TransactionStored;
import com.fdaml.transaction.repository.IdempotencyRecordRepository;
import com.fdaml.transaction.repository.IngestionErrorRepository;
import com.fdaml.transaction.repository.TransactionRepository;
import com.fdaml.transaction.rules.NormalisedTransaction;
import com.fdaml.transaction.rules.TransactionValidator;
import com.fdaml.transaction.rules.Violation;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ingests one transaction event (§6, FR-TXN-1 to FR-TXN-6).
 *
 * <ol>
 *   <li>The {@code Idempotency-Key} is looked up first. Same key and same body returns the original result and
 *       changes nothing; same key with a different body is refused with 409.</li>
 *   <li>The event is validated and normalised. Failures are quarantined in {@code ingestion_errors}.</li>
 *   <li>A {@code source_event_id} or {@code transaction_id} that is already stored under another key is refused
 *       with 409 {@code DUPLICATE_EVENT}: a replayed event never creates a second row.</li>
 *   <li>The row is stored as VALIDATED and {@code TransactionReceived} is sent after commit.</li>
 * </ol>
 */
@Service
public class TransactionIngestionService {

    private static final Pattern KEY = Pattern.compile("[\\x21-\\x7E]{1,100}");

    private final TransactionRepository transactions;
    private final IngestionErrorRepository errors;
    private final IdempotencyRecordRepository idempotency;
    private final TransactionValidator validator;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public TransactionIngestionService(TransactionRepository transactions, IngestionErrorRepository errors,
                                       IdempotencyRecordRepository idempotency, TransactionValidator validator,
                                       ApplicationEventPublisher events, Clock clock) {
        this.transactions = transactions;
        this.errors = errors;
        this.idempotency = idempotency;
        this.validator = validator;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public IngestionOutcome ingest(String idempotencyKey, TransactionEventRequest request, String correlationId) {
        if (idempotencyKey == null || !KEY.matcher(idempotencyKey).matches()) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED,
                    "An Idempotency-Key header (1-100 visible characters) is required");
        }
        String hash = requestHash(request);
        var previous = idempotency.findByIdempotencyKey(idempotencyKey);
        if (previous.isPresent()) {
            return replay(previous.get(), hash);
        }

        Instant now = clock.instant();
        TransactionValidator.Result result = validator.validate(request);
        if (!result.valid()) {
            String errorId = "ING-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
            List<Violation> v = result.violations();
            errors.save(new IngestionError(errorId, clip(request.eventId(), 100), clip(request.transactionId(), 80),
                    idempotencyKey, v.getFirst().reasonCode(), clip(join(v), 1000), now, correlationId));
            idempotency.save(new IdempotencyRecord(idempotencyKey, hash, IdempotencyRecord.Outcome.QUARANTINED,
                    errorId, now));
            return new IngestionOutcome.Quarantined(errorId, v);
        }

        NormalisedTransaction n = result.transaction();
        if (transactions.existsBySourceEventId(n.sourceEventId())) {
            throw new ApiException(ErrorCode.DUPLICATE_EVENT,
                    "Event " + n.sourceEventId() + " has already been received; nothing was changed");
        }
        if (transactions.existsByTransactionId(n.transactionId())) {
            throw new ApiException(ErrorCode.DUPLICATE_EVENT,
                    "Transaction " + n.transactionId() + " has already been received; nothing was changed");
        }
        TransactionRecord saved = transactions.save(new TransactionRecord(n.transactionId(), n.sourceEventId(),
                n.customerId(), n.transactionType(), n.channel(), n.direction(), n.amount(), n.currency(),
                n.eventTime(), now, ProcessingStatus.VALIDATED, correlationId));
        idempotency.save(new IdempotencyRecord(idempotencyKey, hash, IdempotencyRecord.Outcome.STORED,
                saved.getTransactionId(), now));
        events.publishEvent(new TransactionStored(saved.getId(), new TransactionReceivedV1(n.sourceEventId(),
                n.transactionId(), n.customerId(), n.eventTime(), n.amount(), n.currency(), n.transactionType(),
                n.channel(), n.direction()), correlationId));
        return new IngestionOutcome.Created(TransactionDto.from(saved));
    }

    private IngestionOutcome replay(IdempotencyRecord previous, String hash) {
        if (!previous.getRequestHash().equals(hash)) {
            throw new ApiException(ErrorCode.CONFLICT,
                    "This Idempotency-Key was already used for a different request");
        }
        if (previous.getOutcome() == IdempotencyRecord.Outcome.QUARANTINED) {
            IngestionError error = errors.findByErrorId(previous.getReference()).orElseThrow();
            List<Violation> v = Arrays.stream(error.getDetails().split(","))
                    .map(s -> s.split(":", 2)).filter(p -> p.length == 2)
                    .map(p -> new Violation(p[0], p[1])).toList();
            return new IngestionOutcome.Quarantined(error.getErrorId(), v);
        }
        TransactionRecord stored = transactions.findByTransactionId(previous.getReference()).orElseThrow();
        return new IngestionOutcome.Replayed(TransactionDto.from(stored));
    }

    /** SHA-256 over the submitted fields in a fixed order; 100.5 and 100.50 count as the same amount. */
    static String requestHash(TransactionEventRequest r) {
        BigDecimal amount = r.amount() == null ? null : r.amount().stripTrailingZeros();
        String canonical = String.join("\u001f", String.valueOf(r.eventId()), String.valueOf(r.transactionId()),
                String.valueOf(r.customerId()), String.valueOf(r.transactionTimestamp()),
                amount == null ? "null" : amount.toPlainString(), String.valueOf(r.currency()),
                String.valueOf(r.transactionType()), String.valueOf(r.channel()), String.valueOf(r.direction()));
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String join(List<Violation> v) {
        return v.stream().map(Violation::toString).collect(Collectors.joining(","));
    }

    private static String clip(String s, int max) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.length() <= max ? t : t.substring(0, max);
    }
}
