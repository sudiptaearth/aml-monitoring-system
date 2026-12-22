package com.fdaml.alert.service;

import static com.fdaml.alert.support.TestTokens.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fdaml.alert.events.CaseEventConsumer;
import com.fdaml.common.audit.AuditTrail;
import com.fdaml.common.events.AuditEventV1;
import com.fdaml.common.events.CaseAlertLinkedV1;
import com.fdaml.common.events.CaseStatusChangedV1;
import com.fdaml.common.events.DomainEvent;
import com.fdaml.common.events.EventEnvelope;
import com.fdaml.common.events.RuleMatchedV1;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

/** Assigning and closing an alert, and following the case opened from it. */
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class AlertWorkTest {

    private static final String ID = "AL-10001";
    private static final String ANALYST = bearer("USR-101", "AML_ANALYST");
    private static final String FRAUD = bearer("USR-104", "FRAUD_ANALYST");
    private static final String MANAGER = bearer("USR-103", "COMPLIANCE_MANAGER");
    private static final String AUDITOR = bearer("USR-105", "AUDITOR");
    private static final String WHY = "Salary bonus, confirmed by payslip";
    private static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");
    private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules().build();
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
    private AlertRecorder recorder;
    @Autowired
    private AlertWorkService work;
    @Autowired
    private MockMvc mvc;

    @BeforeEach
    void oneAlert() {
        AUDITED.clear();
        recorder.record(new RuleMatchedV1("m1", "CUS-1", "T1", "TM-001", "High value", 1, "HIGH", "REASON", "Why", "{}",
                T0, T0, T0, 1, List.of(new RuleMatchedV1.TransactionEvidence("T1", "ev-1", T0, BigDecimal.TEN, "INR",
                        "WIRE", "ONLINE", "OUTGOING"))), "corr");
    }

    private ResultActions send(String token, String path, String body) throws Exception {
        return mvc.perform(post("/api/v1/alerts/" + ID + path).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions assign(String token, String userId, long version) throws Exception {
        return send(token, "/assignments", "{\"assigneeId\":\"%s\",\"version\":%d}".formatted(userId, version));
    }

    private ResultActions close(String token, String rationale, long version) throws Exception {
        return send(token, "/dispositions", "{\"outcome\":\"FALSE_POSITIVE\",\"rationale\":\"%s\",\"version\":%d}"
                .formatted(rationale, version));
    }

    private ResultActions view(String token) throws Exception {
        return mvc.perform(get("/api/v1/alerts/" + ID).header("Authorization", token));
    }

    private void receive(DomainEvent event) {
        new CaseEventConsumer(work).onMessage(JSON.writeValueAsString(
                EventEnvelope.wrap(event, "case-management-service", "corr")));
    }

    private static CaseStatusChangedV1 moved(String from, String to) {
        return new CaseStatusChangedV1("CASE-2026-00001", from, to, "USR-103", "Meera Manager", null, T0);
    }

    @Test
    void anAnalystTakesTheAlertAndClosesItWithARationale() throws Exception {
        view(ANALYST).andExpect(jsonPath("$.canAssign").value(true)).andExpect(jsonPath("$.canClose").value(false));
        close(ANALYST, WHY, 0).andExpect(status().isForbidden());
        assign(ANALYST, "USR-101", 0).andExpect(status().isOk())
                .andExpect(jsonPath("$.alert.status").value("IN_REVIEW"))
                .andExpect(jsonPath("$.alert.assigneeName").value("Arjun Analyst"))
                .andExpect(jsonPath("$.canClose").value(true));
        close(ANALYST, "too short", 1).andExpect(status().isBadRequest());
        close(ANALYST, WHY, 0).andExpect(status().isConflict());
        close(ANALYST, WHY, 1).andExpect(status().isOk())
                .andExpect(jsonPath("$.alert.status").value("CLOSED_FALSE_POSITIVE"))
                .andExpect(jsonPath("$.actions[1].detail").value(WHY))
                .andExpect(jsonPath("$.canAssign").value(false)).andExpect(jsonPath("$.canClose").value(false));
        close(ANALYST, WHY, 2).andExpect(status().isConflict());

        assertThat(AUDITED).extracting(AuditEventV1::action, AuditEventV1::outcome).containsExactly(
                org.assertj.core.groups.Tuple.tuple("ALERT_CLOSED", "DENIED"),
                org.assertj.core.groups.Tuple.tuple("ALERT_ASSIGNED", "SUCCESS"),
                org.assertj.core.groups.Tuple.tuple("ALERT_CLOSED", "SUCCESS"));
        assertThat(AUDITED).allSatisfy(e -> assertThat(e.toString()).doesNotContain(WHY));
    }

    @Test
    void someoneElsesAlertIsReadOnlyForAnalystsButNotForAManager() throws Exception {
        assign(ANALYST, "USR-101", 0);
        assign(FRAUD, "USR-104", 1).andExpect(status().isForbidden());
        close(FRAUD, WHY, 1).andExpect(status().isForbidden());
        assign(AUDITOR, "USR-101", 1).andExpect(status().isForbidden());
        view(AUDITOR).andExpect(status().isOk()).andExpect(jsonPath("$.canAssign").value(false));
        assign(MANAGER, "USR-999", 1).andExpect(status().isUnprocessableContent());
        assign(MANAGER, "USR-104", 1).andExpect(status().isOk());
        mvc.perform(get("/api/v1/alerts?assignee=me").header("Authorization", FRAUD))
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/v1/alerts?assignee=unassigned").header("Authorization", FRAUD))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void theAlertFollowsItsCaseAndRepeatsChangeNothing() throws Exception {
        var linked = new CaseAlertLinkedV1("CASE-2026-00001", ID, "USR-101", "Arjun Analyst", T0);
        receive(linked);
        receive(linked);
        receive(new CaseAlertLinkedV1("CASE-2026-00002", "AL-99999", "USR-101", "Arjun Analyst", T0));
        view(ANALYST).andExpect(jsonPath("$.alert.status").value("LINKED_TO_CASE"))
                .andExpect(jsonPath("$.alert.caseId").value("CASE-2026-00001"))
                .andExpect(jsonPath("$.actions.length()").value(1))
                .andExpect(jsonPath("$.canClose").value(false)).andExpect(jsonPath("$.canAssign").value(false));
        receive(moved("NEW", "ASSIGNED"));
        receive(moved("PENDING_APPROVAL", "CLOSED_REVIEWED"));
        receive(moved("PENDING_APPROVAL", "CLOSED_REVIEWED"));
        receive(linked);
        view(ANALYST).andExpect(jsonPath("$.alert.status").value("CLOSED_WITH_CASE"))
                .andExpect(jsonPath("$.actions.length()").value(2))
                .andExpect(jsonPath("$.actions[1].actorName").value("Meera Manager"));
        receive(moved("CLOSED_REVIEWED", "REOPENED"));
        view(ANALYST).andExpect(jsonPath("$.alert.status").value("LINKED_TO_CASE"));
        new CaseEventConsumer(work).onMessage("{not json");
    }

    @Test
    void everyRoleSeesTheCounts() throws Exception {
        String viewer = bearer("USR-106", "READ_ONLY_MANAGEMENT");
        mvc.perform(get("/api/v1/alerts/summary").header("Authorization", viewer)).andExpect(status().isOk())
                .andExpect(jsonPath("$.open").value(1)).andExpect(jsonPath("$.unassigned").value(1))
                .andExpect(jsonPath("$.openBySeverity.HIGH").value(1))
                .andExpect(jsonPath("$.openBySeverity.CRITICAL").value(0));
        assign(ANALYST, "USR-101", 0);
        close(ANALYST, WHY, 1);
        mvc.perform(get("/api/v1/alerts/summary").header("Authorization", viewer))
                .andExpect(jsonPath("$.open").value(0)).andExpect(jsonPath("$.closed").value(1))
                .andExpect(jsonPath("$.unassigned").value(0));
        mvc.perform(get("/api/v1/alerts?status=OPEN").header("Authorization", ANALYST))
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/v1/alerts/summary")).andExpect(status().isUnauthorized());
        assertThat(AUDITED).hasSize(2);
    }
}
