package com.fdaml.monitoring.service;

import static com.fdaml.monitoring.support.TestTokens.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fdaml.common.events.EventEnvelope;
import com.fdaml.common.events.TransactionReceivedV1;
import com.fdaml.monitoring.events.RuleMatchPublisher;
import com.fdaml.monitoring.events.TransactionReceivedConsumer;
import com.fdaml.monitoring.repository.MonitoringResultRepository;
import com.fdaml.monitoring.repository.RuleMatchRepository;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.KafkaException;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class TransactionMonitorTest {

    private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules().build();

    @Autowired
    private TransactionMonitor monitor;
    @Autowired
    private MonitoringResultRepository results;
    @Autowired
    private RuleMatchRepository matches;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private CustomerRiskClient customerRisk;

    private static TransactionReceivedV1 event(String id, String type, String amount, String currency, String time) {
        return new TransactionReceivedV1("ev-" + id, id, "CUS-1", Instant.parse(time), new BigDecimal(amount), currency,
                type, "BRANCH", "INCOMING");
    }

    private static String message(TransactionReceivedV1 event) {
        return JSON.writeValueAsString(EventEnvelope.wrap(event, "transaction-service", "corr-1"));
    }

    @Test
    void highCustomerRiskCreatesAMatchWithTheRiskSnapshot() {
        when(customerRisk.enabled()).thenReturn(true);
        when(customerRisk.current("CUS-1")).thenReturn(new CustomerRiskClient.Snapshot(
                "CUS-1", 71, "HIGH", "risk-v1", Instant.parse("2026-12-01T00:00:00Z")));
        var txn = event("RISK-T1", "WIRE", "1", "INR", "2026-12-01T10:00:00Z");
        monitor.evaluate(txn, "corr");
        monitor.evaluate(txn, "corr");
        assertThat(monitor.unpublishedMatches("RISK-T1")).singleElement().satisfies(m -> {
            assertThat(m.ruleCode()).isEqualTo("RISK-001");
            assertThat(m.parameters()).contains("\"riskScore\":71", "\"riskBand\":\"HIGH\"");
            assertThat(m.transactions()).singleElement().satisfies(t ->
                    assertThat(t.transactionId()).isEqualTo("RISK-T1"));
        });
        assertThat(results.findAll()).singleElement().satisfies(r ->
                assertThat(r.getOutcome()).isEqualTo("MATCHED"));
    }

    @Test
    void unavailableCustomerRiskRollsBackMonitoringForRetry() {
        when(customerRisk.enabled()).thenReturn(true);
        when(customerRisk.current("CUS-1")).thenThrow(new IllegalStateException("risk unavailable"));
        var txn = event("RISK-T2", "WIRE", "1", "INR", "2026-12-01T10:00:00Z");
        assertThatThrownBy(() -> monitor.evaluate(txn, "corr")).isInstanceOf(IllegalStateException.class);
        assertThat(results.count()).isZero();
        assertThat(matches.count()).isZero();
    }

    @Test
    void veryHighRiskMatchesButLowAndMediumRiskDoNot() {
        when(customerRisk.enabled()).thenReturn(true);
        when(customerRisk.current("CUS-1")).thenReturn(
                new CustomerRiskClient.Snapshot("CUS-1", 25, "LOW", "v1", Instant.now()),
                new CustomerRiskClient.Snapshot("CUS-1", 45, "MEDIUM", "v1", Instant.now()),
                new CustomerRiskClient.Snapshot("CUS-1", 80, "VERY_HIGH", "v1", Instant.now()));
        for (int i = 1; i <= 3; i++) {
            monitor.evaluate(event("RISK-B" + i, "WIRE", "1", "INR", "2026-12-01T10:00:00Z"), "corr");
        }

        assertThat(monitor.unpublishedMatches("RISK-B1")).isEmpty();
        assertThat(monitor.unpublishedMatches("RISK-B2")).isEmpty();
        assertThat(monitor.unpublishedMatches("RISK-B3")).singleElement()
                .satisfies(m -> assertThat(m.ruleCode()).isEqualTo("RISK-001"));
    }

    @Test
    void conflictingGovernedRuleDoesNotProduceAmbiguousRiskResults() {
        jdbc.update("update monitoring_rules set rule_code = 'RISK-001' where rule_code = 'TM-001'");
        when(customerRisk.enabled()).thenReturn(true);
        when(customerRisk.current("CUS-1")).thenReturn(new CustomerRiskClient.Snapshot(
                "CUS-1", 71, "HIGH", "v1", Instant.now()));
        assertThatThrownBy(() -> monitor.evaluate(
                event("RISK-CONFLICT", "WIRE", "1", "INR", "2026-12-01T10:00:00Z"), "corr"))
                .isInstanceOf(IllegalStateException.class);
        assertThat(results.count()).isZero();
        assertThat(matches.count()).isZero();
    }

    @Test
    void theFourthDepositRaisesAMatchWithAllFourAsEvidence() {
        for (int i = 1; i <= 4; i++) {
            monitor.evaluate(event("T" + i, "CASH_DEPOSIT", "4900" + i, "INR", "2026-12-01T1" + i + ":00:00Z"), "corr");
        }
        assertThat(results.count()).isEqualTo(4);
        assertThat(monitor.unpublishedMatches("T3")).isEmpty();
        assertThat(monitor.unpublishedMatches("T4")).singleElement().satisfies(m -> {
            assertThat(m.ruleCode()).isEqualTo("TM-002");
            assertThat(m.ruleVersion()).isEqualTo(1);
            assertThat(m.severity()).isEqualTo("HIGH");
            assertThat(m.transactionCount()).isEqualTo(4);
            assertThat(m.transactions()).extracting(t -> t.transactionId()).containsExactly("T1", "T2", "T3", "T4");
        });
    }

    @Test
    void aFailedSendIsRetriedWithoutEvaluatingTwice() {
        RuleMatchPublisher publisher = mock(RuleMatchPublisher.class);
        doThrow(new KafkaException("down")).doNothing().when(publisher).publish(any(), any());
        var consumer = new TransactionReceivedConsumer(monitor, publisher);
        String json = message(event("T1", "WIRE", "2000000", "INR", "2026-12-01T10:00:00Z"));

        assertThatThrownBy(() -> consumer.onMessage(json)).isInstanceOf(KafkaException.class);
        consumer.onMessage(json);
        consumer.onMessage(json);

        verify(publisher, times(2)).publish(any(), any());
        assertThat(matches.count()).isEqualTo(1);
        assertThat(matches.findAll().getFirst().getPublishedAt()).isNotNull();
    }

    @Test
    void unreadableMessagesAreSkipped() {
        RuleMatchPublisher publisher = mock(RuleMatchPublisher.class);
        doNothing().when(publisher).publish(any(), any());
        new TransactionReceivedConsumer(monitor, publisher).onMessage("{not json");
        assertThat(results.count()).isZero();
    }

    @Test
    void rulesOutsideTheirDatesOrWithBadParametersDoNotMatchAndDoNotBlock() {
        jdbc.update("update rule_versions set effective_to = '2026-11-30' where rule_id = "
                + "(select id from monitoring_rules where rule_code = 'TM-001')");
        jdbc.update("update rule_versions set parameters = '{}' where rule_id = "
                + "(select id from monitoring_rules where rule_code = 'TM-003')");
        monitor.evaluate(event("T1", "WIRE", "2000000", "INR", "2026-12-01T10:00:00Z"), "corr");
        assertThat(matches.count()).isZero();
        assertThat(results.findAll()).singleElement().satisfies(r -> {
            assertThat(r.getRulesEvaluated()).isEqualTo("TM-002 v1");
            assertThat(r.getWarnings()).contains("TM-003 v1: could not be evaluated");
        });
    }

    @Test
    void changingAParameterChangesWhatMatches() {
        jdbc.update("update rule_versions set parameters = '{\"thresholds\":{\"INR\":100}}' where rule_id = "
                + "(select id from monitoring_rules where rule_code = 'TM-001')");
        monitor.evaluate(event("T1", "WIRE", "150", "INR", "2026-12-01T10:00:00Z"), "corr");
        assertThat(matches.count()).isEqualTo(1);
    }

    @Test
    void rulesAreListedForGovernanceRolesOnly() throws Exception {
        mvc.perform(get("/api/v1/rules").header("Authorization", bearer("USR-1", "AML_ANALYST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[1].ruleCode").value("TM-002"))
                .andExpect(jsonPath("$.content[1].parameters.minimumCount").value(4));
        mvc.perform(get("/api/v1/rules").header("Authorization", bearer("USR-1", "AUDITOR")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/rules")).andExpect(status().isUnauthorized());
        monitor.evaluate(event("T1", "WIRE", "2000000", "INR", "2026-12-01T10:00:00Z"), "corr");
        mvc.perform(get("/api/v1/monitoring-results/summary").header("Authorization", bearer("USR-1", "AML_ANALYST")))
                .andExpect(jsonPath("$.evaluated").value(1)).andExpect(jsonPath("$.matched").value(1));
    }

    @Test
    void monitoringResultIncludesPublishedMatchesAndEnforcesAccess() throws Exception {
        monitor.evaluate(event("T1", "WIRE", "2000000", "INR", "2026-12-01T10:00:00Z"), "corr");
        monitor.evaluate(event("T2", "PAYMENT", "1", "INR", "2026-12-01T10:00:00Z"), "corr");
        monitor.markPublished("T1", matches.findAll().getFirst().getMatchId());

        mvc.perform(get("/api/v1/monitoring-results/transactions/T1")
                        .header("Authorization", bearer("USR-1", "AML_ANALYST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionId").value("T1"))
                .andExpect(jsonPath("$.outcome").value("MATCHED"))
                .andExpect(jsonPath("$.matches[0].ruleCode").value("TM-001"))
                .andExpect(jsonPath("$.matches[0].ruleVersion").value(1));
        mvc.perform(get("/api/v1/monitoring-results/transactions/T2")
                        .header("Authorization", bearer("USR-1", "AML_ANALYST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("NO_MATCH"))
                .andExpect(jsonPath("$.matches").isEmpty());
        mvc.perform(get("/api/v1/monitoring-results/transactions/UNKNOWN")
                        .header("Authorization", bearer("USR-1", "AML_ANALYST")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/monitoring-results/transactions/T1")
                        .header("Authorization", bearer("USR-1", "COMPLIANCE_ADMIN")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/monitoring-results/transactions/T1"))
                .andExpect(status().isUnauthorized());
    }
}
