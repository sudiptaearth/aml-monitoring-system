package com.fdaml.customerrisk.controller;

import static com.fdaml.customerrisk.support.TestTokens.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fdaml.common.audit.AuditTrail;
import com.fdaml.common.events.AuditEventV1;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Import(CustomerRiskWorkControllerTest.AuditConfig.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CustomerRiskWorkControllerTest {

    private static final String BASE = "/api/v1/customers/";
    private static final String ANALYST = bearer("USR-101", "AML_ANALYST");
    private static final List<AuditEventV1> EVENTS = new CopyOnWriteArrayList<>();

    @TestConfiguration
    static class AuditConfig {
        @Bean
        @Primary
        AuditTrail capturingAudit(Clock clock) {
            return new AuditTrail(EVENTS::add, clock);
        }
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void clearAudit() {
        EVENTS.clear();
    }

    @Test
    void exposesCurrentRiskFactorCatalogueToAuthorizedReaders() throws Exception {
        mvc.perform(get(BASE + "risk-factors").header("Authorization", ANALYST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("INDIVIDUAL"))
                .andExpect(jsonPath("$[0].dimension").value("CUSTOMER_PROFILE"))
                .andExpect(jsonPath("$[0].rating").value(15));
        mvc.perform(get(BASE + "risk-factors")).andExpect(status().isUnauthorized());
    }

    @Test
    void startsAndPersistsReviewWithTheAuthenticatedActor() throws Exception {
        mvc.perform(post(BASE + "CUS-10025/risk-reviews").header("Authorization", ANALYST)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Scheduled review\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reviewId").isNotEmpty())
                .andExpect(jsonPath("$.customerId").value("CUS-10025"))
                .andExpect(jsonPath("$.startedBy").value("USR-101"))
                .andExpect(jsonPath("$.reason").value("Scheduled review"));

        assertThat(jdbc.queryForObject("select count(*) from risk_reviews where started_by = ?",
                Integer.class, "USR-101")).isEqualTo(1);
        assertThat(EVENTS).anyMatch(e -> e.action().equals("RISK_REVIEW_STARTED")
                && e.actorId().equals("USR-101") && e.entityId().equals("CUS-10025"));
    }

    @Test
    void recordsAssessmentAndShowsItInProfileHistory() throws Exception {
        String customerId = "CUS-10024";
        int before = jdbc.queryForObject("select count(*) from risk_assessments a join customer_profiles c "
                + "on a.customer_profile_id = c.id where c.customer_id = ?", Integer.class, customerId);
        mvc.perform(post(BASE + customerId + "/risk-assessments").header("Authorization", ANALYST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"factors\":[],\"rationale\":\"Missing information requires review\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.riskScore").value(60))
                .andExpect(jsonPath("$.riskBand").value("HIGH"))
                .andExpect(jsonPath("$.reviewStatus").value("REVIEW_REQUIRED"))
                .andExpect(jsonPath("$.methodologyVersion").value("RISK-MODEL-1.0"))
                .andExpect(jsonPath("$.factors", hasSize(7)))
                .andExpect(jsonPath("$.history[0].assessedBy").value("USR-101"))
                .andExpect(jsonPath("$.history", hasSize(before + 1)));

        mvc.perform(get(BASE + customerId + "/risk-profile").header("Authorization", ANALYST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riskScore").value(60))
                .andExpect(jsonPath("$.history", hasSize(before + 1)));
        assertThat(EVENTS).anyMatch(e -> e.action().equals("RISK_ASSESSMENT_RECORDED")
                && e.actorId().equals("USR-101") && e.entityId().equals(customerId));
    }

    @Test
    void scoresProvidedFactorsUsingTheExistingMethodology() throws Exception {
        mvc.perform(post(BASE + "CUS-10022/risk-assessments").header("Authorization", ANALYST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "factors": ["COMPANY_LAYERED", "JURISDICTION_ELEVATED", "CROSS_BORDER_PAYMENTS",
                                              "VOLUME_HIGH", "SCREENING_RESOLVED", "BEHAVIOUR_MATERIAL_DEVIATION",
                                              "DILIGENCE_REVIEW_DUE"],
                                  "rationale": "Review of synthetic risk factors"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.riskScore").value(68))
                .andExpect(jsonPath("$.riskBand").value("HIGH"))
                .andExpect(jsonPath("$.reasonCodes", hasSize(2)));
    }

    @Test
    void refusesInvalidFactorsAndUnknownCustomers() throws Exception {
        mvc.perform(post(BASE + "CUS-10023/risk-assessments").header("Authorization", ANALYST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"factors\":[\"INDIVIDUAL\",\"COMPANY_SIMPLE\"],\"rationale\":\"Review\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(BASE + "CUS-10023/risk-assessments").header("Authorization", ANALYST)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"factors\":[null],\"rationale\":\"Review\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(BASE + "CUS-404/risk-reviews").header("Authorization", ANALYST)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Review\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(post(BASE + "CUS-404/risk-assessments").header("Authorization", ANALYST)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"factors\":[],\"rationale\":\"Review\"}"))
                .andExpect(status().isNotFound());
        assertThat(EVENTS).isEmpty();
    }

    @Test
    void rejectsUnauthorizedWrites() throws Exception {
        String body = "{\"reason\":\"Review\"}";
        mvc.perform(post(BASE + "CUS-10025/risk-reviews").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(BASE + "CUS-10025/risk-reviews")
                        .header("Authorization", bearer("USR-104", "FRAUD_ANALYST"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(post(BASE + "CUS-10025/risk-assessments")
                        .header("Authorization", bearer("USR-001", "COMPLIANCE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"factors\":[],\"rationale\":\"Review\"}"))
                .andExpect(status().isForbidden());
    }
}
