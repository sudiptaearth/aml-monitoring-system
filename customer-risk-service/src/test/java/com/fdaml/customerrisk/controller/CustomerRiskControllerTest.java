package com.fdaml.customerrisk.controller;

import static com.fdaml.customerrisk.support.TestTokens.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fdaml.customerrisk.config.DemoCustomerSeeder;
import com.fdaml.customerrisk.entity.CustomerProfile;
import com.fdaml.customerrisk.repository.CustomerProfileRepository;
import com.fdaml.customerrisk.rules.RiskBand;
import java.util.Comparator;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class CustomerRiskControllerTest {

    private static final String BASE = "/api/v1/customers";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CustomerProfileRepository customers;

    @Autowired
    private DemoCustomerSeeder seeder;

    @Autowired
    private JdbcTemplate jdbc;

    private ResultActions asAnalyst(String url) throws Exception {
        return mvc.perform(get(url).header("Authorization", bearer("USR-101", "AML_ANALYST")));
    }

    @Test
    void listsHighestRiskFirst() throws Exception {
        CustomerProfile top = customers.findAll().stream()
                .max(Comparator.comparingInt(CustomerProfile::getRiskScore)).orElseThrow();
        asAnalyst(BASE + "?size=5").andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(500))
                .andExpect(jsonPath("$.content", hasSize(5)))
                .andExpect(jsonPath("$.content[0].riskScore").value(top.getRiskScore()));
    }

    @Test
    void demoDataCoversEveryBandAndSeedingAgainAddsNothing() {
        assertThat(customers.findAll().stream().map(CustomerProfile::getRiskBand).collect(Collectors.toSet()))
                .containsExactlyInAnyOrder(RiskBand.values());
        seeder.run(null);
        assertThat(customers.count()).isEqualTo(500);
    }

    @Test
    void seedingAddsOnlyTheMissingCustomersWithTheSameScores() {
        CustomerProfile last = customers.findByCustomerId("CUS-10500").orElseThrow();
        jdbc.update("delete from risk_factors where assessment_id in (select a.id from risk_assessments a "
                + "where a.customer_profile_id = ?)", last.getId());
        jdbc.update("delete from risk_assessments where customer_profile_id = ?", last.getId());
        jdbc.update("delete from customer_profiles where id = ?", last.getId());
        seeder.run(null);
        assertThat(customers.count()).isEqualTo(500);
        assertThat(customers.findByCustomerId("CUS-10500").orElseThrow().getRiskScore()).isEqualTo(last.getRiskScore());
    }

    @Test
    void filtersCombine() throws Exception {
        asAnalyst(BASE + "?riskBand=HIGH&customerType=COMPANY&reviewStatus=REVIEW_REQUIRED&size=100")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].riskBand", everyItem(is("HIGH"))))
                .andExpect(jsonPath("$.content[*].customerType", everyItem(is("COMPANY"))));
        asAnalyst(BASE + "?search=cus-10025").andExpect(jsonPath("$.content[*].customerId", contains("CUS-10025")));
        asAnalyst(BASE + "?search=%25").andExpect(jsonPath("$.totalElements").value(0));
        asAnalyst(BASE + "?riskBand=EXTREME").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void explainsTheCaseStudySampleCustomer() throws Exception {
        asAnalyst(BASE + "/CUS-10025/risk-profile").andExpect(status().isOk())
                .andExpect(jsonPath("$.riskScore").value(68))
                .andExpect(jsonPath("$.riskBand").value("HIGH"))
                .andExpect(jsonPath("$.methodologyVersion").value("RISK-MODEL-1.0"))
                .andExpect(jsonPath("$.reviewStatus").value("REVIEW_REQUIRED"))
                .andExpect(jsonPath("$.reasonCodes", contains("ACTIVITY_DEVIATION", "DUE_DILIGENCE_REVIEW_DUE")))
                .andExpect(jsonPath("$.factors", hasSize(7)))
                .andExpect(jsonPath("$.history", hasSize(2)))
                .andExpect(jsonPath("$.history[0].riskScore").value(68));
    }

    @Test
    void unknownCustomerIsNotFound() throws Exception {
        asAnalyst(BASE + "/CUS-404/risk-profile").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"COMPLIANCE_ADMIN", "AUDITOR", "READ_ONLY_MANAGEMENT"})
    void otherRolesAreRefused(String role) throws Exception {
        mvc.perform(get(BASE).header("Authorization", bearer("USR-1", role))).andExpect(status().isForbidden());
    }

    @Test
    void requiresAToken() throws Exception {
        mvc.perform(get(BASE)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }
}
