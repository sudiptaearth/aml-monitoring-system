package com.fdaml.monitoring.service;

import static com.fdaml.monitoring.support.TestTokens.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fdaml.common.audit.AuditTrail;
import com.fdaml.common.events.AuditEventV1;
import com.fdaml.common.events.Topics;
import com.fdaml.common.events.TransactionReceivedV1;
import com.fdaml.monitoring.events.MonitoringResultRelay;
import com.fdaml.monitoring.repository.MonitoringResultRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Changing thresholds with a second person's approval, and announcing results to the transaction service. */
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class RuleChangeTest {

    private static final String ADMIN = bearer("USR-001", "COMPLIANCE_ADMIN");
    private static final String MANAGER = bearer("USR-103", "COMPLIANCE_MANAGER");
    private static final List<AuditEventV1> AUDITED = new CopyOnWriteArrayList<>();

    @TestConfiguration
    static class Config {
        @Bean
        @Primary
        AuditTrail capturingAuditTrail(Clock clock) {
            return new AuditTrail(AUDITED::add, clock);
        }
    }

    @Autowired
    private TransactionMonitor monitor;
    @Autowired
    private MonitoringResultRepository results;
    @Autowired
    private MockMvc mvc;

    @BeforeEach
    void clear() {
        AUDITED.clear();
    }

    private static String thresholds(String inr) {
        return "{\"thresholds\":{\"INR\":%s,\"USD\":12000,\"EUR\":11000,\"AED\":44000}}".formatted(inr);
    }

    private ResultActions propose(String token, String rule, String parameters) throws Exception {
        return mvc.perform(post("/api/v1/rules/" + rule + "/versions").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"parameters\":%s,\"reason\":\"Too many low-value alerts\"}".formatted(parameters)));
    }

    private ResultActions decide(String token, boolean approve) throws Exception {
        return mvc.perform(post("/api/v1/rules/TM-001/versions/2/decision").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"approve\":" + approve + "}"));
    }

    private void evaluate(String id, String amount, Instant at) {
        monitor.evaluate(new TransactionReceivedV1("ev-" + id, id, "CUS-1", at, new BigDecimal(amount), "INR", "WIRE",
                "BRANCH", "INCOMING"), "corr");
    }

    @Test
    void anApprovedChangeAppliesFromTodayAndOldTransactionsKeepTheOldThreshold() throws Exception {
        propose(ADMIN, "TM-001", thresholds("2000000")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.ruleVersion").value(2));
        propose(MANAGER, "TM-001", thresholds("3000000")).andExpect(status().isConflict());
        decide(ADMIN, true).andExpect(status().isForbidden());

        Instant now = Instant.now();
        evaluate("BEFORE", "1500000", now);
        assertThat(monitor.unpublishedMatches("BEFORE")).hasSize(1);

        decide(MANAGER, true).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"));
        decide(MANAGER, true).andExpect(status().isConflict());
        evaluate("AFTER", "1500000", now);
        evaluate("LATE", "1500000", now.minus(5, ChronoUnit.DAYS));
        evaluate("BIG", "2500000", now);
        assertThat(monitor.unpublishedMatches("AFTER")).isEmpty();
        assertThat(monitor.unpublishedMatches("LATE")).singleElement()
                .satisfies(m -> assertThat(m.ruleVersion()).isEqualTo(1));
        assertThat(monitor.unpublishedMatches("BIG")).singleElement()
                .satisfies(m -> assertThat(m.ruleVersion()).isEqualTo(2));

        mvc.perform(get("/api/v1/rules").header("Authorization", ADMIN))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.content[1].status").value("RETIRED"));
        assertThat(AUDITED).extracting(AuditEventV1::action).containsExactly("RULE_CHANGE_PROPOSED",
                "RULE_VERSION_ACTIVATED", "RULE_VERSION_ACTIVATED");
        assertThat(AUDITED).extracting(AuditEventV1::outcome).containsExactly("SUCCESS", "DENIED", "SUCCESS");
        assertThat(AUDITED).allSatisfy(e -> assertThat(e.entityId()).isEqualTo("TM-001-v2"));
    }

    @Test
    void aRejectedChangeNeverApplies() throws Exception {
        propose(ADMIN, "TM-001", thresholds("100"));
        decide(MANAGER, false).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REJECTED"));
        evaluate("T", "500", Instant.now());
        assertThat(monitor.unpublishedMatches("T")).isEmpty();
        propose(ADMIN, "TM-001", thresholds("2000000")).andExpect(jsonPath("$.ruleVersion").value(3));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1000000", "0", "-5", "\"many\"", "10.123", "null"})
    void unusableThresholdsAreRefused(String value) throws Exception {
        propose(ADMIN, "TM-001", thresholds(value)).andExpect(status().isBadRequest());
    }

    @Test
    void onlyKnownParametersWithinLimitsAreAccepted() throws Exception {
        propose(ADMIN, "TM-001", "{\"thresholds\":{\"INR\":5}}").andExpect(status().isBadRequest());
        String structuring = "{\"transactionType\":\"%s\",\"currency\":\"INR\",\"amountFrom\":%s,"
                + "\"amountBelow\":50000,\"minimumCount\":%s,\"windowHours\":48}";
        propose(ADMIN, "TM-002", structuring.formatted("CASH_DEPOSIT", "60000", "4")).andExpect(status().isBadRequest());
        propose(ADMIN, "TM-002", structuring.formatted("CASH_DEPOSIT", "40000", "3.5")).andExpect(status().isBadRequest());
        propose(ADMIN, "TM-002", structuring.formatted("WIRE", "40000", "4")).andExpect(status().isBadRequest());
        propose(ADMIN, "TM-002", structuring.formatted("CASH_DEPOSIT", "40000", "3")).andExpect(status().isCreated());
        propose(ADMIN, "TM-404", "{}").andExpect(status().isNotFound());
        propose(bearer("USR-101", "AML_ANALYST"), "TM-001", thresholds("5")).andExpect(status().isForbidden());
    }

    @Test
    @SuppressWarnings("unchecked")
    void resultsAreAnnouncedOnceAndAgainOnlyAfterAFailure() {
        evaluate("T1", "5", Instant.now());
        evaluate("T2", "5", Instant.now());
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        when(kafka.send(any(String.class), any(), any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("down")))
                .thenReturn(CompletableFuture.completedFuture(null));
        var relay = new MonitoringResultRelay(results, kafka, Clock.systemUTC());
        relay.announce();
        assertThat(results.findFirst500ByAnnouncedAtIsNullOrderById()).hasSize(2);
        relay.announce();
        relay.announce();
        assertThat(results.findFirst500ByAnnouncedAtIsNullOrderById()).isEmpty();
        verify(kafka, times(4)).send(eq(Topics.TRANSACTIONS_MONITORED), any(), any());
    }
}
