package com.fdaml.casemgmt.controller;

import static com.fdaml.casemgmt.support.TestTokens.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fdaml.casemgmt.events.CapturingAuditPublisher;
import com.fdaml.casemgmt.events.CaseEvents;
import com.fdaml.common.events.AuditEventV1;
import com.fdaml.common.events.CaseAlertLinkedV1;
import com.fdaml.common.events.CaseStatusChangedV1;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@RecordApplicationEvents
@Import(CapturingAuditPublisher.Config.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CaseControllerTest {

    private static final String ANALYST = bearer("USR-101", "AML_ANALYST");
    private static final String OTHER_ANALYST = bearer("USR-199", "AML_ANALYST");
    private static final String INVESTIGATOR = bearer("USR-102", "SENIOR_INVESTIGATOR");
    private static final String MANAGER = bearer("USR-103", "COMPLIANCE_MANAGER");
    private static final String WHY = "The pattern is explained in the notes above.";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CapturingAuditPublisher audit;

    @Autowired
    private ApplicationEvents raised;

    @BeforeEach
    void clearAudit() {
        audit.clear();
    }

    @Test
    void caseAssignmentNotifiesOnlyItsRecipientAndCanBeMarkedRead() throws Exception {
        String id = open(ANALYST);
        assign(ANALYST, id, "USR-102").andExpect(status().isOk());
        String json = mvc.perform(get("/api/v1/notifications").header("Authorization", INVESTIGATOR))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].caseId").value(id))
                .andExpect(jsonPath("$.content[0].readAt").isEmpty())
                .andReturn().getResponse().getContentAsString();
        int notificationId = JsonPath.read(json, "$.content[0].id");
        mvc.perform(get("/api/v1/notifications").header("Authorization", OTHER_ANALYST))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", empty()));
        mvc.perform(post("/api/v1/notifications/{id}/read", notificationId).header("Authorization", OTHER_ANALYST))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/notifications/{id}/read", notificationId).header("Authorization", INVESTIGATOR))
                .andExpect(status().isOk()).andExpect(jsonPath("$.readAt").isNotEmpty());
        mvc.perform(post("/api/v1/notifications/{id}/read", notificationId).header("Authorization", INVESTIGATOR))
                .andExpect(status().isOk()).andExpect(jsonPath("$.readAt").isNotEmpty());
        mvc.perform(get("/api/v1/notifications")).andExpect(status().isUnauthorized());
    }

    @Test
    void taskRemindersFollowCaseOwnerAndDisappearWhenCompleted() throws Exception {
        String id = open(ANALYST);
        assign(ANALYST, id, "USR-101").andExpect(status().isOk());
        long initialVersion = version(id);
        String created = send(ANALYST, id, "tasks", "{\"title\":\"Review documents\","
                + "\"dueAt\":\"2020-01-01T00:00:00Z\",\"version\":" + initialVersion + "}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.tasks[0].title").value("Review documents"))
                .andReturn().getResponse().getContentAsString();
        int taskId = JsonPath.read(created, "$.tasks[0].id");
        send(ANALYST, id, "tasks", "{\"title\":\"Old version\",\"dueAt\":\"2020-01-01T00:00:00Z\","
                + "\"version\":" + initialVersion + "}").andExpect(status().isConflict());
        mvc.perform(get("/api/v1/tasks/reminders").header("Authorization", ANALYST))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].caseId").value(id));
        mvc.perform(get("/api/v1/tasks/reminders").header("Authorization", OTHER_ANALYST))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", empty()));
        assign(ANALYST, id, "USR-102").andExpect(status().isOk());
        mvc.perform(get("/api/v1/tasks/reminders").header("Authorization", ANALYST))
                .andExpect(jsonPath("$.content", empty()));
        mvc.perform(get("/api/v1/tasks/reminders").header("Authorization", INVESTIGATOR))
                .andExpect(jsonPath("$.content", hasSize(1)));
        send(ANALYST, id, "tasks/" + taskId + "/complete", "{\"version\":" + version(id) + "}")
                .andExpect(status().isForbidden());
        send(INVESTIGATOR, id, "tasks/" + taskId + "/complete", "{\"version\":" + version(id) + "}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.tasks[0].completedAt").isNotEmpty());
        mvc.perform(get("/api/v1/tasks/reminders").header("Authorization", INVESTIGATOR))
                .andExpect(jsonPath("$.content", empty()));
    }

    @Test
    void caseFromAlertIsAssignedWorkedClosedAndReopenedWithEveryChangeAudited() throws Exception {
        String id = open(ANALYST);
        assign(ANALYST, id, "USR-101").andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.status").value("ASSIGNED"))
                .andExpect(jsonPath("$.summary.ownerName").value("Arjun Analyst"));
        move(ANALYST, id, "UNDER_INVESTIGATION", null, null).andExpect(status().isOk());
        note(ANALYST, id).andExpect(status().isOk())
                .andExpect(jsonPath("$.notes[0].body").value("Called the branch."))
                .andExpect(jsonPath("$.notes[0].id").isNumber())
                .andExpect(jsonPath("$.notes[0].authorName").value("Name of USR-101"));
        move(ANALYST, id, "PENDING_APPROVAL", "RECOMMEND_NO_ACTION", WHY).andExpect(status().isOk());
        move(MANAGER, id, "CLOSED_REVIEWED", "NO_CONCERN", WHY).andExpect(status().isOk())
                .andExpect(jsonPath("$.canAddNote").value(false));
        move(MANAGER, id, "REOPENED", "NEW_INFORMATION", WHY).andExpect(status().isOk());
        assign(MANAGER, id, "USR-102").andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.status").value("ASSIGNED"))
                .andExpect(jsonPath("$.alerts[0].alertId").value("AL-10082"))
                .andExpect(jsonPath("$.statusChanges.length()").value(6))
                // The portal keys its history list on these ids.
                .andExpect(jsonPath("$.statusChanges[*].id", hasSize(6)))
                .andExpect(jsonPath("$.assignments[*].id", hasSize(2)))
                .andExpect(jsonPath("$.alerts[0].id").isNumber());

        assertThat(audit.events()).extracting(AuditEventV1::action).containsExactly("CASE_CREATED",
                "CASE_ALERT_LINKED", "CASE_ASSIGNED", "CASE_UNDER_INVESTIGATION", "CASE_NOTE_ADDED",
                "CASE_PENDING_APPROVAL", "CASE_CLOSED_REVIEWED", "CASE_REOPENED", "CASE_ASSIGNED");
        assertThat(audit.events()).allSatisfy(e -> {
            assertThat(e.outcome()).isEqualTo("SUCCESS");
            assertThat(e.correlationId()).isNotBlank();
            assertThat(e.toString()).doesNotContain(WHY).doesNotContain("Called the branch");
        });
        assertThat(audit.events().get(6)).satisfies(e -> {
            assertThat(e.actorId()).isEqualTo("USR-103");
            assertThat(e.entityId()).isEqualTo(id);
            assertThat(e.reasonCode()).isEqualTo("NO_CONCERN");
        });
    }

    @Test
    void otherServicesAreToldAboutTheLinkedAlertAndEveryStatusChange() throws Exception {
        String id = open(ANALYST);
        assign(ANALYST, id, "USR-101");
        assertThat(raised.stream(CaseEvents.Raised.class).map(CaseEvents.Raised::event)).satisfiesExactly(
                e -> assertThat(e).isInstanceOfSatisfying(CaseAlertLinkedV1.class, l -> {
                    assertThat(l.caseId()).isEqualTo(id);
                    assertThat(l.alertId()).isEqualTo("AL-10082");
                }),
                e -> assertThat(e).isInstanceOfSatisfying(CaseStatusChangedV1.class, c -> {
                    assertThat(c.fromStatus()).isEqualTo("NEW");
                    assertThat(c.toStatus()).isEqualTo("ASSIGNED");
                }));
    }

    @Test
    void anAlertCannotHaveTwoOpenCases() throws Exception {
        String id = open(ANALYST);
        mvc.perform(post("/api/v1/cases").header("Authorization", INVESTIGATOR).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Again\",\"priority\":\"HIGH\",\"alertId\":\"AL-10082\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Alert AL-10082 already has an open case: " + id));
    }

    @Test
    void countsCoverWhatTheUserMayOpen() throws Exception {
        String id = open(ANALYST);
        assign(ANALYST, id, "USR-101");
        mvc.perform(get("/api/v1/cases/summary").header("Authorization", ANALYST))
                .andExpect(jsonPath("$.open").value(1)).andExpect(jsonPath("$.mine").value(1));
        mvc.perform(get("/api/v1/cases/summary").header("Authorization", OTHER_ANALYST))
                .andExpect(jsonPath("$.open").value(0));
        mvc.perform(get("/api/v1/cases/summary").header("Authorization", bearer("USR-106", "READ_ONLY_MANAGEMENT")))
                .andExpect(jsonPath("$.open").value(1)).andExpect(jsonPath("$.mine").value(0));
        mvc.perform(get("/api/v1/cases/summary").header("Authorization", bearer("USR-104", "FRAUD_ANALYST")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/cases?open=false").header("Authorization", MANAGER))
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/v1/cases?open=true").header("Authorization", MANAGER))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void caseAnalyticsShowsDailyOpeningsClosuresAndOpenAgeing() throws Exception {
        String closed = open(ANALYST);
        assign(ANALYST, closed, "USR-101");
        move(ANALYST, closed, "UNDER_INVESTIGATION", null, null);
        move(ANALYST, closed, "PENDING_APPROVAL", "RECOMMEND_NO_ACTION", WHY);
        move(MANAGER, closed, "CLOSED_REVIEWED", "NO_CONCERN", WHY).andExpect(status().isOk());
        open(ANALYST, "AL-10083");
        mvc.perform(get("/api/v1/cases/analytics").header("Authorization", ANALYST))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/cases/analytics").header("Authorization", MANAGER))
                .andExpect(status().isOk()).andExpect(jsonPath("$.daily.length()").value(30))
                .andExpect(jsonPath("$.daily[29].opened").value(2))
                .andExpect(jsonPath("$.daily[29].closures").value(1))
                .andExpect(jsonPath("$.ageing.under7Days").value(1))
                .andExpect(jsonPath("$.ageing.days7To30").value(0));
    }

    @Test
    void movesOutsideTheStateMachineAre409AndChangeNothing() throws Exception {
        String id = open(ANALYST);
        audit.clear();
        move(MANAGER, id, "CLOSED_REVIEWED", "NO_CONCERN", WHY).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_CASE_TRANSITION"));
        mvc.perform(get("/api/v1/cases/" + id).header("Authorization", ANALYST))
                .andExpect(jsonPath("$.summary.status").value("NEW"));
        assertThat(audit.events()).isEmpty();
    }

    @Test
    void submitterAndOwnerCannotCloseTheirOwnCase() throws Exception {
        String id = open(ANALYST);
        assign(ANALYST, id, "USR-101");
        move(ANALYST, id, "UNDER_INVESTIGATION", null, null);
        move(INVESTIGATOR, id, "PENDING_APPROVAL", "RECOMMEND_NO_ACTION", WHY)
                .andExpect(jsonPath("$.allowedTransitions[*].action", contains("RETURN")));
        audit.clear();
        move(ANALYST, id, "CLOSED_REVIEWED", "NO_CONCERN", WHY).andExpect(status().isForbidden());
        move(INVESTIGATOR, id, "CLOSED_REVIEWED", "NO_CONCERN", WHY).andExpect(status().isForbidden());
        assertThat(audit.events()).extracting(AuditEventV1::outcome).containsExactly("DENIED", "DENIED");
        // Handing the case over while approval is pending would sidestep the check.
        assign(INVESTIGATOR, id, "USR-103").andExpect(status().isForbidden());
        move(MANAGER, id, "CLOSED_REVIEWED", "NO_CONCERN", WHY).andExpect(status().isOk());
    }

    @Test
    void reasonAndRationaleAreRequiredWhereListed() throws Exception {
        String id = open(ANALYST);
        assign(ANALYST, id, "USR-101");
        move(ANALYST, id, "UNDER_INVESTIGATION", null, null);
        move(ANALYST, id, "ESCALATED", null, WHY).andExpect(status().isBadRequest());
        move(ANALYST, id, "ESCALATED", "NOT_A_REASON", WHY).andExpect(status().isBadRequest());
        move(ANALYST, id, "ESCALATED", "COMPLEX_PATTERN", "too short").andExpect(status().isBadRequest());
        move(ANALYST, id, "ESCALATED", "COMPLEX_PATTERN", WHY).andExpect(status().isOk());
    }

    @Test
    void anotherAnalystCannotSeeOrChangeAnAssignedCase() throws Exception {
        String id = open(ANALYST);
        mvc.perform(get("/api/v1/cases/" + id).header("Authorization", OTHER_ANALYST)).andExpect(status().isOk());
        assign(ANALYST, id, "USR-101");
        mvc.perform(get("/api/v1/cases/" + id).header("Authorization", OTHER_ANALYST))
                .andExpect(status().isNotFound());
        note(OTHER_ANALYST, id).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/cases").header("Authorization", OTHER_ANALYST))
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/v1/cases").header("Authorization", INVESTIGATOR))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void creatorWhoIsNotTheOwnerCanReadButNotAddNotes() throws Exception {
        String id = open(ANALYST);
        assign(ANALYST, id, "USR-102").andExpect(jsonPath("$.canAddNote").value(false))
                .andExpect(jsonPath("$.canAssign").value(false))
                .andExpect(jsonPath("$.allowedTransitions", empty()));
        audit.clear();
        note(ANALYST, id).andExpect(status().isForbidden());
        assertThat(audit.events()).singleElement().extracting(AuditEventV1::outcome).isEqualTo("DENIED");
    }

    @Test
    void staleVersionIs409() throws Exception {
        String id = open(ANALYST);
        long stale = version(id);
        assign(ANALYST, id, "USR-101");
        send(MANAGER, id, "assignments", "{\"assigneeId\":\"USR-102\",\"version\":" + stale + "}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    void assigningToSomeoneWhoCannotWorkCasesIs422() throws Exception {
        assign(ANALYST, open(ANALYST), "USR-106").andExpect(status().is(422));
    }

    @Test
    void repeatedCreateWithTheSameKeyOpensOneCase() throws Exception {
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/v1/cases").header("Authorization", ANALYST).header("Idempotency-Key", "k-1")
                    .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"One\",\"priority\":\"LOW\"}"))
                    .andExpect(status().isCreated());
        }
        mvc.perform(get("/api/v1/cases").header("Authorization", ANALYST))
                .andExpect(jsonPath("$.totalElements").value(1));
        assertThat(audit.events()).hasSize(1);
    }

    @Test
    void queueFiltersByOwnerStatusPriorityAndAlert() throws Exception {
        String mine = open(ANALYST);
        open(ANALYST, "AL-10083");
        assign(ANALYST, mine, "USR-101");
        expectCount("owner", "me", 1);
        expectCount("owner", "unassigned", 1);
        expectCount("status", "ASSIGNED", 1);
        expectCount("priority", "LOW", 0);
        expectCount("alertId", "AL-10082", 1);
        expectCount("alertId", "AL-1", 0);
    }

    @Test
    void rolesWithoutCaseAccessAreForbidden() throws Exception {
        for (String role : new String[] {"AUDITOR", "FRAUD_ANALYST", "READ_ONLY_MANAGEMENT", "COMPLIANCE_ADMIN"}) {
            mvc.perform(get("/api/v1/cases").header("Authorization", bearer("USR-9", role)))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/v1/cases")).andExpect(status().isUnauthorized());
    }

    @Test
    void evidenceMetadataIsUnverifiedAndFollowsCaseAccessAndVersionRules() throws Exception {
        String id = open(ANALYST);
        assign(ANALYST, id, "USR-101");
        long current = version(id);
        String checksum = "a".repeat(64);
        String body = "{\"fileName\":\"statement.pdf\",\"externalReference\":\"EVIDENCE-123\","
                + "\"declaredSha256\":\"" + checksum + "\",\"version\":" + current + "}";
        audit.clear();
        send(ANALYST, id, "evidence", body).andExpect(status().isOk())
                .andExpect(jsonPath("$.evidence[0].fileName").value("statement.pdf"))
                .andExpect(jsonPath("$.evidence[0].declaredSha256").value(checksum))
                .andExpect(jsonPath("$.evidence[0].verificationStatus").value("UNVERIFIED"));
        assertThat(audit.events()).singleElement().satisfies(e -> {
            assertThat(e.action()).isEqualTo("CASE_EVIDENCE_ADDED");
            assertThat(e.toString()).doesNotContain("statement.pdf", checksum, "EVIDENCE-123");
        });
        send(ANALYST, id, "evidence", body).andExpect(status().isConflict());
        send(OTHER_ANALYST, id, "evidence", body).andExpect(status().isNotFound());
        send(ANALYST, id, "evidence", body.replace(checksum, "not-a-hash"))
                .andExpect(status().isBadRequest());
        move(ANALYST, id, "UNDER_INVESTIGATION", null, null);
        move(ANALYST, id, "PENDING_APPROVAL", "RECOMMEND_NO_ACTION", WHY);
        send(ANALYST, id, "evidence", body.replace("\"version\":" + current, "\"version\":" + version(id)))
                .andExpect(status().isForbidden());
    }

    @Test
    void decisionRequiresAnIndependentManagerAndDoesNotCloseTheCase() throws Exception {
        String id = open(ANALYST);
        assign(ANALYST, id, "USR-101");
        String request = "{\"decision\":\"NO_FILING\",\"rationale\":\"The investigation found no concern.\","
                + "\"version\":%d}";
        send(MANAGER, id, "decisions", request.formatted(version(id))).andExpect(status().isConflict());
        move(ANALYST, id, "UNDER_INVESTIGATION", null, null);
        move(INVESTIGATOR, id, "PENDING_APPROVAL", "RECOMMEND_NO_ACTION", WHY);
        long submittedVersion = version(id);
        send(INVESTIGATOR, id, "decisions", request.formatted(submittedVersion)).andExpect(status().isForbidden());
        send(ANALYST, id, "decisions", request.formatted(submittedVersion)).andExpect(status().isForbidden());
        send(MANAGER, id, "decisions", request.formatted(submittedVersion).replace(
                "The investigation found no concern.", "short")).andExpect(status().isBadRequest());
        audit.clear();
        send(MANAGER, id, "decisions", request.formatted(submittedVersion)).andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.decisions[0].decision").value("NO_FILING"))
                .andExpect(jsonPath("$.canRecordDecision").value(false));
        assertThat(audit.events()).singleElement().satisfies(e -> {
            assertThat(e.action()).isEqualTo("CASE_DECISION_RECORDED");
            assertThat(e.reasonCode()).isEqualTo("NO_FILING");
            assertThat(e.toString()).doesNotContain("The investigation found no concern.");
        });
        send(MANAGER, id, "decisions", request.formatted(version(id))).andExpect(status().isConflict());
        move(MANAGER, id, "CLOSED_REVIEWED", "NO_CONCERN", WHY).andExpect(status().isOk());
        send(MANAGER, id, "decisions", request.formatted(version(id))).andExpect(status().isConflict());
    }

    @Test
    void managerWhoSubmittedCannotDecideAndANewSubmissionAllowsANewDecision() throws Exception {
        String id = open(ANALYST);
        assign(ANALYST, id, "USR-101");
        move(ANALYST, id, "UNDER_INVESTIGATION", null, null);
        move(MANAGER, id, "PENDING_APPROVAL", "RECOMMEND_NO_ACTION", WHY);
        String otherManager = bearer("USR-200", "COMPLIANCE_MANAGER");
        String request = "{\"decision\":\"REPORT_REVIEW_NEEDED\","
                + "\"rationale\":\"Further independent report review is required.\",\"version\":%d}";
        send(MANAGER, id, "decisions", request.formatted(version(id))).andExpect(status().isForbidden());
        send(otherManager, id, "decisions", request.formatted(version(id))).andExpect(status().isOk());
        move(MANAGER, id, "UNDER_INVESTIGATION", "MORE_EVIDENCE_NEEDED", WHY).andExpect(status().isOk());
        move(ANALYST, id, "PENDING_APPROVAL", "RECOMMEND_REPORT_REVIEW", WHY).andExpect(status().isOk());
        send(MANAGER, id, "decisions", request.formatted(version(id))).andExpect(status().isOk())
                .andExpect(jsonPath("$.decisions", hasSize(2)));
    }

    private void expectCount(String param, String value, int count) throws Exception {
        mvc.perform(get("/api/v1/cases").param(param, value).header("Authorization", ANALYST))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(count));
    }

    private String open(String auth) throws Exception {
        return open(auth, "AL-10082");
    }

    private String open(String auth, String alertId) throws Exception {
        String json = mvc.perform(post("/api/v1/cases").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Unusual activity\",\"priority\":\"HIGH\",\"customerId\":\"CUS-1\","
                                + "\"alertId\":\"" + alertId + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(json, "$.summary.caseId");
        assertThat(id).matches("CASE-\\d{4}-\\d{5}");
        return id;
    }

    private long version(String id) throws Exception {
        String json = mvc.perform(get("/api/v1/cases/" + id).header("Authorization", MANAGER))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.summary.version")).longValue();
    }

    private ResultActions assign(String auth, String id, String assignee) throws Exception {
        return send(auth, id, "assignments",
                "{\"assigneeId\":\"" + assignee + "\",\"version\":" + version(id) + "}");
    }

    private ResultActions move(String auth, String id, String to, String reason, String why) throws Exception {
        return send(auth, id, "status-changes", "{\"toStatus\":\"" + to + "\",\"reasonCode\":" + quoted(reason)
                + ",\"rationale\":" + quoted(why) + ",\"version\":" + version(id) + "}");
    }

    private ResultActions note(String auth, String id) throws Exception {
        return send(auth, id, "notes", "{\"body\":\"Called the branch.\"}");
    }

    private ResultActions send(String auth, String id, String path, String body) throws Exception {
        return mvc.perform(post("/api/v1/cases/" + id + "/" + path).header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String quoted(String s) {
        return s == null ? "null" : "\"" + s + "\"";
    }
}
