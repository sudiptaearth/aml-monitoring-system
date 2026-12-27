package com.fdaml.reporting.controller;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fdaml.reporting.dto.DashboardCounts;
import com.fdaml.reporting.service.DashboardSummaryClient;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "fdaml.security.jwt.secret=dashboard-test-secret-with-at-least-32-bytes"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DashboardControllerTest {

    private static final String SECRET = "dashboard-test-secret-with-at-least-32-bytes";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private DashboardSummaryClient client;

    @BeforeEach
    void setUp() {
        when(client.alerts(org.mockito.ArgumentMatchers.anyString())).thenReturn(Optional.of(
                new DashboardCounts.Alerts(10L, 3L, 1L, 4L, 7L, Map.of("HIGH", 2L))));
        when(client.transactions(org.mockito.ArgumentMatchers.anyString())).thenReturn(Optional.of(
                new DashboardCounts.Transactions(20L, 18L, 2L, 1L, 1L)));
        when(client.cases(org.mockito.ArgumentMatchers.anyString())).thenReturn(Optional.of(
                new DashboardCounts.Cases(2L, 1L, 0L, 4L, 1L)));
    }

    @Test
    void requiresAnAuthorizedRoleAndValidToken() throws Exception {
        mvc.perform(get("/api/v1/dashboard/summary")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/dashboard/summary").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/dashboard/summary").header("Authorization", "Bearer "
                        + token("other-audience", "AML_ANALYST")))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/dashboard/summary").header("Authorization", "Bearer "
                        + token("fdaml-api", "TRANSACTION_INGESTION")))
                .andExpect(status().isForbidden());
    }

    @Test
    void forwardsAnalystsOwnTokenForTheirScopedCases() throws Exception {
        String token = token("fdaml-api", "AML_ANALYST");
        mvc.perform(get("/api/v1/dashboard/summary").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.alerts.open").value(3))
                .andExpect(jsonPath("$.cases.mine").value(1))
                .andExpect(jsonPath("$.transactions.total").value(20))
                .andExpect(jsonPath("$.unavailableSections").isEmpty());
        verify(client).alerts(token);
        verify(client).cases(token);
        verify(client).transactions(token);
    }

    @Test
    void fraudAnalystDoesNotReceiveOrQueryCaseCounts() throws Exception {
        String token = token("fdaml-api", "FRAUD_ANALYST");
        mvc.perform(get("/api/v1/dashboard/summary").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cases").doesNotExist())
                .andExpect(jsonPath("$.unavailableSections").isEmpty());
        verify(client, never()).cases(token);
    }

    @Test
    void aSecondCaseRoleAllowsCaseCountsForAFraudAnalyst() throws Exception {
        String token = token("fdaml-api", "FRAUD_ANALYST", "COMPLIANCE_MANAGER");
        mvc.perform(get("/api/v1/dashboard/summary").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cases.mine").value(1));
        verify(client).cases(token);
    }

    @Test
    void returnsAvailableDataAndMarksFailedSections() throws Exception {
        String token = token("fdaml-api", "COMPLIANCE_MANAGER");
        when(client.cases(token)).thenReturn(Optional.empty());
        mvc.perform(get("/api/v1/dashboard/summary").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alerts.total").value(10))
                .andExpect(jsonPath("$.cases").doesNotExist())
                .andExpect(jsonPath("$.transactions.total").value(20))
                .andExpect(jsonPath("$.unavailableSections[0]").value("cases"));
    }

    private static String token(String audience, String... roles) {
        var encoder = new NimbusJwtEncoder(new ImmutableSecret<>(
                new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("fdaml-identity").audience(List.of(audience))
                .subject("USR-101").issuedAt(now).expiresAt(now.plusSeconds(600)).claim("roles", List.of(roles)).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
