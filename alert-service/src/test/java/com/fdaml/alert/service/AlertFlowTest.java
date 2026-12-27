package com.fdaml.alert.service;

import static com.fdaml.alert.support.TestTokens.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fdaml.alert.entity.AlertStatus;
import com.fdaml.alert.events.AlertCreatedPublisher;
import com.fdaml.alert.events.RuleMatchedConsumer;
import com.fdaml.alert.repository.AlertRepository;
import com.fdaml.common.events.RuleMatchedV1;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.KafkaException;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class AlertFlowTest {

    private static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");
    private static final String ANALYST = bearer("USR-101", "AML_ANALYST");

    @Autowired
    private AlertRecorder recorder;
    @Autowired
    private AlertRepository alerts;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private MockMvc mvc;

    private final AlertCreatedPublisher publisher = mock(AlertCreatedPublisher.class);

    /** The exact JSON monitoring-service sends, written out so a change to its shape shows up here. */
    private static String message(String matchId, String customer, String rule, String severity, int day,
                                  String... transactionIds) {
        Instant at = T0.plus(day, ChronoUnit.DAYS);
        String txns = Arrays.stream(transactionIds).map(id -> """
                {"transactionId":"%s","sourceEventId":"ev-%s","transactionTimestamp":"%s","amount":49000.00,
                 "currency":"INR","transactionType":"CASH_DEPOSIT","channel":"BRANCH","direction":"INCOMING"}"""
                .formatted(id, id, at)).collect(Collectors.joining(","));
        return """
                {"eventId":"%s","eventType":"RuleMatched","schemaVersion":1,"occurredAt":"%s",
                 "producer":"monitoring-service","correlationId":"corr-1","payload":{"matchId":"%s","customerId":"%s",
                 "triggeringTransactionId":"%s","ruleCode":"%s","ruleName":"Rule","ruleVersion":1,"severity":"%s",
                 "reasonCode":"REASON","explanation":"Why it matched","parameters":"{\\"minimumCount\\":4}",
                 "windowStart":"%s","windowEnd":"%s","matchedAt":"%s","transactionCount":%d,"transactions":[%s]}}"""
                .formatted(matchId, at, matchId, customer, transactionIds[0], rule, severity, at, at, at,
                        transactionIds.length, txns);
    }

    private void receive(String json) {
        new RuleMatchedConsumer(recorder, publisher).onMessage(json);
    }

    @Test
    void aMatchBecomesAnAlertThatExplainsItself() throws Exception {
        receive(message("m1", "CUS-1", "TM-002", "HIGH", 0, "T1", "T2"));

        mvc.perform(get("/api/v1/alerts").header("Authorization", ANALYST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].alertId").value("AL-10001"))
                .andExpect(jsonPath("$.content[0].status").value("NEW"));
        mvc.perform(get("/api/v1/alerts/AL-10001").header("Authorization", ANALYST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alert.ruleCode").value("TM-002"))
                .andExpect(jsonPath("$.matches[0].explanation").value("Why it matched"))
                .andExpect(jsonPath("$.matches[0].parameters.minimumCount").value(4))
                .andExpect(jsonPath("$.transactions.length()").value(2))
                .andExpect(jsonPath("$.transactions[0].sourceEventId").value("ev-T1"));
    }

    @Test
    void repeatsJoinTheOpenAlertAndRedeliveryChangesNothing() throws Exception {
        String first = message("m1", "CUS-1", "TM-002", "HIGH", 0, "T1", "T2");
        receive(first);
        receive(first);
        receive(message("m2", "CUS-1", "TM-002", "HIGH", 1, "T1", "T2", "T3"));

        assertThat(alerts.findAll()).singleElement().satisfies(a -> assertThat(a.getMatchCount()).isEqualTo(2));
        verify(publisher, times(1)).publish(any(), any());
        mvc.perform(get("/api/v1/alerts/AL-10001").header("Authorization", ANALYST))
                .andExpect(jsonPath("$.matches.length()").value(2))
                .andExpect(jsonPath("$.transactions.length()").value(3));
    }

    @Test
    void riskMatchesCreateOneAlertPerTransactionAndStillDeduplicateRedelivery() {
        String first = message("risk-1", "CUS-1", "RISK-001", "HIGH", 0, "T1");
        receive(first);
        receive(first);
        receive(message("risk-2", "CUS-1", "RISK-001", "HIGH", 0, "T2"));
        assertThat(alerts.count()).isEqualTo(2);
        verify(publisher, times(2)).publish(any(), any());
    }

    @Test
    void anotherCustomerRuleOrPeriodOrAClosedAlertOpensANewOne() {
        receive(message("m1", "CUS-1", "TM-002", "HIGH", 0, "T1"));
        receive(message("m2", "CUS-2", "TM-002", "HIGH", 0, "T2"));
        receive(message("m3", "CUS-1", "TM-001", "MEDIUM", 0, "T1"));
        receive(message("m4", "CUS-1", "TM-002", "HIGH", 8, "T4"));
        assertThat(alerts.count()).isEqualTo(4);

        jdbc.update("update alerts set status = ? where id = 1", AlertStatus.CLOSED_NO_CONCERN.name());
        receive(message("m5", "CUS-1", "TM-002", "HIGH", 0, "T5"));
        assertThat(alerts.count()).isEqualTo(5);
    }

    @Test
    void anAlertThatCouldNotBeAnnouncedIsAnnouncedOnRedelivery() {
        doThrow(new KafkaException("down")).doNothing().when(publisher).publish(any(), any());
        String json = message("m1", "CUS-1", "TM-002", "HIGH", 0, "T1");
        assertThatThrownBy(() -> receive(json)).isInstanceOf(KafkaException.class);
        receive(json);
        receive(json);
        verify(publisher, times(2)).publish(any(), any());
        assertThat(alerts.count()).isEqualTo(1);
    }

    @Test
    void theQueueSortsBySeverityAndFilters() throws Exception {
        receive(message("m1", "CUS-1", "TM-001", "MEDIUM", 0, "T1"));
        receive(message("m2", "CUS-2", "TM-003", "CRITICAL", 0, "T2"));
        receive(message("m3", "CUS-3", "TM-002", "HIGH", 0, "T3"));

        mvc.perform(get("/api/v1/alerts?sort=severity,desc").header("Authorization", ANALYST))
                .andExpect(jsonPath("$.content[0].severity").value("CRITICAL"))
                .andExpect(jsonPath("$.content[1].severity").value("HIGH"))
                .andExpect(jsonPath("$.content[2].severity").value("MEDIUM"));
        mvc.perform(get("/api/v1/alerts?ruleCode=tm-002&status=NEW").header("Authorization", ANALYST))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].customerId").value("CUS-3"));
        mvc.perform(get("/api/v1/alerts?severity=LOUD").header("Authorization", ANALYST))
                .andExpect(status().isBadRequest());
    }

    @Test
    void accessIsCheckedByTheService() throws Exception {
        mvc.perform(get("/api/v1/alerts")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/alerts").header("Authorization", bearer("USR-1", "READ_ONLY_MANAGEMENT")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/alerts/AL-99999").header("Authorization", ANALYST)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/alerts/nonsense").header("Authorization", ANALYST)).andExpect(status().isNotFound());
    }

    @Test
    void dailyAnalyticsCountsCreatedAlertsAndRequiresMetricsRole() throws Exception {
        receive(message("m1", "CUS-1", "TM-002", "HIGH", 0, "T1"));
        mvc.perform(get("/api/v1/alerts/analytics").header("Authorization", ANALYST))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/alerts/analytics")
                        .header("Authorization", bearer("USR-1", "READ_ONLY_MANAGEMENT")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.daily.length()").value(30))
                .andExpect(jsonPath("$.daily[29].created").value(1));
    }
}
