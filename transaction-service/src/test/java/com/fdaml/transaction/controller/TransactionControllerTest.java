package com.fdaml.transaction.controller;

import static com.fdaml.transaction.support.TestTokens.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fdaml.transaction.events.TransactionMonitoredConsumer;
import com.fdaml.common.dto.MonitoringResultDto;
import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.transaction.repository.IngestionErrorRepository;
import com.fdaml.transaction.repository.TransactionRepository;
import com.fdaml.transaction.service.TransactionStatusUpdater;
import com.fdaml.transaction.service.MonitoringResultClient;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class TransactionControllerTest {

    private static final String ADMIN = bearer("USR-100", "COMPLIANCE_ADMIN");
    private static final String ANALYST = bearer("USR-101", "AML_ANALYST");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TransactionRepository transactions;

    @Autowired
    private IngestionErrorRepository errors;

    @Autowired
    private TransactionStatusUpdater statusUpdater;

    @MockitoBean
    private MonitoringResultClient monitoring;

    private static String event(String eventId, String txnId, String customer, String amount, String direction) {
        return """
                {"eventId":"%s","transactionId":"%s","customerId":"%s",
                 "transactionTimestamp":"2026-10-24T01:15:00Z","amount":%s,"currency":"INR",
                 "transactionType":"TRANSFER","channel":"ONLINE","direction":"%s"}"""
                .formatted(eventId, txnId, customer, amount, direction);
    }

    private ResultActions ingest(String key, String body) throws Exception {
        var req = post("/api/v1/transactions/events").header("Authorization", ADMIN)
                .contentType(MediaType.APPLICATION_JSON).content(body);
        if (key != null) {
            req.header("Idempotency-Key", key);
        }
        return mvc.perform(req);
    }

    @Test
    void storesAValidEventAndMarksItPendingMonitoringOnceTheEventIsSent() throws Exception {
        ingest("key-1", event("txn-event-1", "TXN-1", "CUS-10025", "185000", "OUTGOING"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transactionId").value("TXN-1"))
                .andExpect(jsonPath("$.amount").value(185000.00))
                .andExpect(jsonPath("$.processingStatus").value("VALIDATED"));

        mvc.perform(get("/api/v1/transactions/TXN-1").header("Authorization", ANALYST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processingStatus").value("MONITORING_PENDING"))
                .andExpect(jsonPath("$.transactionTimestamp").value("2026-10-24T01:15:00Z"));
    }

    @Test
    void replayingTheSameRequestChangesNothing() throws Exception {
        String body = event("txn-event-1", "TXN-1", "CUS-10025", "100.50", "OUTGOING");
        ingest("key-1", body).andExpect(status().isCreated());
        ingest("key-1", body)
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andExpect(jsonPath("$.transactionId").value("TXN-1"));
        // The same event under a new key is still a duplicate.
        ingest("key-2", body)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_EVENT"));

        assertThat(transactions.count()).isEqualTo(1);
    }

    @Test
    void reusingAKeyForADifferentRequestIsAConflict() throws Exception {
        ingest("key-1", event("txn-event-1", "TXN-1", "CUS-10025", "100", "OUTGOING")).andExpect(status().isCreated());
        ingest("key-1", event("txn-event-1", "TXN-1", "CUS-10025", "999", "OUTGOING"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    void anInvalidEventReturns400AndIsQuarantinedOnce() throws Exception {
        String bad = event("txn-event-9", "TXN-9", "CUS-10025", "-1", "SIDEWAYS");
        String errorId = ingest("key-9", bad)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").value(containsString("amount:INVALID_AMOUNT")))
                .andExpect(jsonPath("$.message").value(containsString("direction:UNSUPPORTED_VALUE")))
                .andReturn().getResponse().getContentAsString().replaceAll(".*quarantined as (ING-[0-9A-F]+).*", "$1");
        assertThat(errorId).startsWith("ING-");

        // Retrying the same bad request returns the same quarantine record and adds nothing.
        ingest("key-9", bad).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString(errorId)));
        assertThat(errors.count()).isEqualTo(1);
        assertThat(transactions.count()).isZero();

        mvc.perform(get("/api/v1/transactions/ingestion-errors").header("Authorization", ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].errorId").value(errorId))
                .andExpect(jsonPath("$.content[0].reasonCode").value("INVALID_AMOUNT"))
                .andExpect(jsonPath("$.content[0].sourceEventId").value("txn-event-9"));
    }

    @Test
    void anIdempotencyKeyIsRequired() throws Exception {
        ingest(null, event("txn-event-1", "TXN-1", "CUS-10025", "100", "OUTGOING"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(startsWith("An Idempotency-Key header")));
    }

    @Test
    void searchFiltersByCustomerAmountAndDirectionNewestFirst() throws Exception {
        ingest("k1", event("e1", "TXN-1", "CUS-1", "50", "OUTGOING")).andExpect(status().isCreated());
        ingest("k2", event("e2", "TXN-2", "CUS-1", "5000", "INCOMING")).andExpect(status().isCreated());
        ingest("k3", event("e3", "TXN-3", "CUS-2", "7000", "OUTGOING")).andExpect(status().isCreated());

        mvc.perform(get("/api/v1/transactions").param("customerId", "CUS-1").header("Authorization", ANALYST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get("/api/v1/transactions").param("amountMin", "1000").param("direction", "outgoing")
                        .header("Authorization", ANALYST))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].transactionId").value("TXN-3"));
        mvc.perform(get("/api/v1/transactions").param("amountMin", "10").param("amountMax", "1")
                        .header("Authorization", ANALYST))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rolesAreEnforcedByTheServiceItself() throws Exception {
        String body = event("e1", "TXN-1", "CUS-1", "50", "OUTGOING");
        mvc.perform(post("/api/v1/transactions/events").header("Authorization", ANALYST)
                        .header("Idempotency-Key", "k").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(get("/api/v1/transactions").header("Authorization", bearer("USR-106", "READ_ONLY_MANAGEMENT")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/transactions").header("Authorization", bearer("USR-105", "AUDITOR")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/transactions/ingestion-errors").header("Authorization", ANALYST))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/transactions")).andExpect(status().isUnauthorized());
        assertThat(transactions.count()).isZero();
    }

    @Test
    void unknownTransactionIs404() throws Exception {
        mvc.perform(get("/api/v1/transactions/TXN-404").header("Authorization", ANALYST))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void monitoringResultsRequireAnExistingTransactionAndAuthorizedRole() throws Exception {
        ingest("k-result", event("evt-result", "TXN-RESULT", "CUS-1", "10", "OUTGOING"))
                .andExpect(status().isCreated());
        when(monitoring.get(eq("TXN-RESULT"), anyString())).thenReturn(new MonitoringResultDto(
                "TXN-RESULT", "CUS-1", "MATCHED", "TM-001 v1", null,
                Instant.parse("2026-12-01T10:00:00Z"), List.of()));

        mvc.perform(get("/api/v1/transactions/TXN-RESULT/monitoring-results").header("Authorization", ANALYST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionId").value("TXN-RESULT"))
                .andExpect(jsonPath("$.outcome").value("MATCHED"));
        mvc.perform(get("/api/v1/transactions/TXN-RESULT/monitoring-results").header("Authorization", ADMIN))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/transactions/TXN-RESULT/monitoring-results"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/transactions/UNKNOWN/monitoring-results").header("Authorization", ANALYST))
                .andExpect(status().isNotFound());
        verify(monitoring).get(eq("TXN-RESULT"), anyString());
        verifyNoMoreInteractions(monitoring);
    }

    @Test
    void pendingMonitoringReturnsNotFound() throws Exception {
        ingest("k-pending", event("evt-pending", "TXN-PENDING", "CUS-1", "10", "OUTGOING"))
                .andExpect(status().isCreated());
        when(monitoring.get(eq("TXN-PENDING"), anyString()))
                .thenThrow(new ApiException(ErrorCode.NOT_FOUND, "No monitoring result is available"));
        mvc.perform(get("/api/v1/transactions/TXN-PENDING/monitoring-results").header("Authorization", ANALYST))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("No monitoring result is available"));
    }

    @Test
    void aMonitoringResultMovesTheTransactionToMonitoredOnceAndIsCounted() throws Exception {
        ingest("k-1", event("evt-1", "TXN-1", "CUS-1", "10", "OUTGOING")).andExpect(status().isCreated());
        ingest("k-2", event("evt-2", "TXN-2", "CUS-1", "10", "OUTGOING")).andExpect(status().isCreated());
        var consumer = new TransactionMonitoredConsumer(statusUpdater);
        String result = """
                {"eventId":"e","eventType":"TransactionMonitored","schemaVersion":1,"occurredAt":"2026-12-01T10:00:00Z",
                 "producer":"monitoring-service","correlationId":"c","payload":{"transactionId":"%s",
                 "outcome":"%s","evaluatedAt":"2026-12-01T10:00:00Z"}}""";
        consumer.onMessage(result.formatted("TXN-1", "MATCHED"));
        consumer.onMessage(result.formatted("TXN-1", "NO_MATCH"));
        consumer.onMessage(result.formatted("TXN-UNKNOWN", "MATCHED"));
        consumer.onMessage("{not json");

        mvc.perform(get("/api/v1/transactions?monitoringOutcome=MATCHED").header("Authorization", ANALYST))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].processingStatus").value("MONITORED"));
        mvc.perform(get("/api/v1/transactions/summary").header("Authorization", bearer("U", "READ_ONLY_MANAGEMENT")))
                .andExpect(jsonPath("$.total").value(2)).andExpect(jsonPath("$.monitored").value(1))
                .andExpect(jsonPath("$.matched").value(1)).andExpect(jsonPath("$.waiting").value(1));
    }
}
