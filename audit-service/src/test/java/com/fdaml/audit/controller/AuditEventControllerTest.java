package com.fdaml.audit.controller;

import static com.fdaml.audit.support.TestTokens.bearer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fdaml.audit.service.AuditRecorder;
import com.fdaml.audit.support.TestTokens;
import com.fdaml.common.events.AuditEventV1;
import com.fdaml.common.events.EventEnvelope;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class AuditEventControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AuditRecorder recorder;

    @BeforeEach
    void seed() {
        record("USR-101", "AML_ANALYST", "LOGIN_SUCCEEDED", "SUCCESS");
        record("USR-101", "AML_ANALYST", "LOGOUT", "SUCCESS");
        record("USR-105", "AUDITOR", "LOGIN_FAILED", "FAILURE");
        record("USR-103", "COMPLIANCE_MANAGER", "LOGIN_SUCCEEDED", "SUCCESS");
    }

    private void record(String actor, String role, String action, String outcome) {
        recorder.record(EventEnvelope.wrap(new AuditEventV1(actor, role, action, "USER", actor, Instant.now(),
                "corr-" + actor, outcome, null), "identity-service", "corr-" + actor));
    }

    @Test
    void auditorSeesEveryRecordNewestFirst() throws Exception {
        mvc.perform(get("/api/v1/audit-events").header("Authorization", bearer("USR-105", "AUDITOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].actorId").value("USR-103"))
                .andExpect(jsonPath("$.content[0].auditEventId").isNotEmpty())
                .andExpect(jsonPath("$.content[0].recordHash").doesNotExist());
    }

    @Test
    void analystSeesOnlyTheirOwnRecords() throws Exception {
        mvc.perform(get("/api/v1/audit-events").header("Authorization", bearer("USR-101", "AML_ANALYST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].actorId").value(org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is("USR-101"))));
        // Asking for someone else's records still returns only their own (nothing).
        mvc.perform(get("/api/v1/audit-events").param("actorId", "USR-103")
                        .header("Authorization", bearer("USR-101", "AML_ANALYST")))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void fraudAnalystAndViewerAreForbidden() throws Exception {
        mvc.perform(get("/api/v1/audit-events").header("Authorization", bearer("USR-104", "FRAUD_ANALYST")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(get("/api/v1/audit-events").header("Authorization", bearer("USR-106", "READ_ONLY_MANAGEMENT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void noTokenOrWrongAudienceIs401() throws Exception {
        mvc.perform(get("/api/v1/audit-events")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/audit-events")
                        .header("Authorization", "Bearer " + TestTokens.token("USR-105", "other", "AUDITOR")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void filtersByActionOutcomeAndDate() throws Exception {
        String auth = bearer("USR-103", "COMPLIANCE_MANAGER");
        mvc.perform(get("/api/v1/audit-events").param("action", "login_succeeded").header("Authorization", auth))
                .andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get("/api/v1/audit-events").param("outcome", "FAILURE").header("Authorization", auth))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].actorId").value("USR-105"));
        mvc.perform(get("/api/v1/audit-events").param("timestampFrom", "2000-01-01").param("timestampTo", "2000-01-02")
                        .header("Authorization", auth))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void thereIsNoWayToDeleteOrEdit() throws Exception {
        String auth = bearer("USR-001", "COMPLIANCE_ADMIN");
        mvc.perform(delete("/api/v1/audit-events").header("Authorization", auth))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void auditorCanRunIntegrityCheckButAnalystCannot() throws Exception {
        mvc.perform(post("/api/v1/audit-events/integrity-checks").header("Authorization", bearer("USR-105", "AUDITOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.eventsChecked").value(4));
        mvc.perform(post("/api/v1/audit-events/integrity-checks")
                        .header("Authorization", bearer("USR-101", "AML_ANALYST")))
                .andExpect(status().isForbidden());
    }
}
