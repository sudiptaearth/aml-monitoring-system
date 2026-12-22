package com.fdaml.transaction.repository;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fdaml.transaction.entity.ProcessingStatus;
import com.fdaml.transaction.entity.TransactionRecord;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

/** The database itself refuses a second row for the same source event (FR-TXN-4), whatever the service does. */
@SpringBootTest
@ActiveProfiles("test")
class TransactionRepositoryTest {

    @Autowired
    private TransactionRepository repository;

    private static TransactionRecord record(String txnId, String sourceEventId) {
        Instant now = Instant.now();
        return new TransactionRecord(txnId, sourceEventId, "CUS-1", "TRANSFER", "ONLINE", "OUTGOING",
                new BigDecimal("10.00"), "INR", now, now, ProcessingStatus.VALIDATED, null);
    }

    @Test
    void rejectsADuplicateSourceEventId() {
        repository.saveAndFlush(record("TXN-A", "evt-dup"));
        assertThatThrownBy(() -> repository.saveAndFlush(record("TXN-B", "evt-dup")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsADuplicateTransactionId() {
        repository.saveAndFlush(record("TXN-C", "evt-1"));
        assertThatThrownBy(() -> repository.saveAndFlush(record("TXN-C", "evt-2")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
