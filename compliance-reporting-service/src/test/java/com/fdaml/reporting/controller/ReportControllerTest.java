package com.fdaml.reporting.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.reporting.service.CaseReferenceClient;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import javax.crypto.spec.SecretKeySpec;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = "fdaml.security.jwt.secret=report-test-secret-with-at-least-32-bytes")
@ActiveProfiles("test")
@AutoConfigureMockMvc
class ReportControllerTest {
    private static final String SECRET = "report-test-secret-with-at-least-32-bytes";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private CaseReferenceClient cases;

    @Test
    void enforcesClosedCaseIndependentApprovalAndSubmissionWorkflow() throws Exception {
        String author = token("author-1", "COMPLIANCE_MANAGER");
        String reviewer = token("reviewer-1", "COMPLIANCE_MANAGER");
        String auditor = token("auditor-1", "AUDITOR");
        String body = """
                {"type":"REGULATORY","caseId":"CASE-1","title":"=Review","narrative":"A detailed synthetic case review."}
                """;
        String response = mvc.perform(post("/api/v1/compliance-reports").header("Authorization", "Bearer " + author)
                        .header("Idempotency-Key", "case-report-1").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn().getResponse().getContentAsString();
        String id = JSON.readTree(response).get("reportId").asString();
        verify(cases).requireClosed("CASE-1", author);

        transition(id, "validate", author, 0).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        mvc.perform(get("/api/v1/compliance-reports/{id}/export", id).header("Authorization", "Bearer " + reviewer))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/v1/compliance-reports/{id}/export/pdf", id).header("Authorization", "Bearer " + reviewer))
                .andExpect(status().isConflict());
        transition(id, "submit-review", author, 1).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"));
        transition(id, "approve", author, 2).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/compliance-reports/{id}", id).header("Authorization", "Bearer " + auditor))
                .andExpect(status().isNotFound());
        transition(id, "approve", reviewer, 1).andExpect(status().isConflict());
        transition(id, "approve", reviewer, 2).andExpect(status().isOk())
                .andExpect(jsonPath("$.approvedBy").value("reviewer-1"));
        mvc.perform(get("/api/v1/compliance-reports/{id}", id).header("Authorization", "Bearer " + auditor))
                .andExpect(status().isOk()).andExpect(jsonPath("$.history.length()").value(4));
        mvc.perform(get("/api/v1/compliance-reports/{id}/export", id).header("Authorization", "Bearer " + auditor))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("\"title\",\"'=Review\"")));
        mvc.perform(get("/api/v1/compliance-reports/{id}/export", id)
                        .header("Authorization", "Bearer " + token("investigator-1", "SENIOR_INVESTIGATOR")))
                .andExpect(status().isForbidden());
        byte[] pdf = mvc.perform(get("/api/v1/compliance-reports/{id}/export/pdf", id)
                        .header("Authorization", "Bearer " + auditor))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn().getResponse().getContentAsByteArray();
        try (var document = Loader.loadPDF(pdf)) {
            assertThat(new PDFTextStripper().getText(document)).contains(id, "=Review", "A detailed synthetic case review.");
        }
        mvc.perform(get("/api/v1/compliance-reports/{id}/export/pdf", id)
                        .header("Authorization", "Bearer " + token("investigator-1", "SENIOR_INVESTIGATOR")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/compliance-reports/{id}/submit", id).header("Authorization", "Bearer " + reviewer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":3,\"reference\":\"SIM-123\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SUBMITTED"));
        mvc.perform(post("/api/v1/compliance-reports/{id}/acknowledge", id).header("Authorization", "Bearer " + reviewer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":4,\"reference\":\"ACK-123\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACKNOWLEDGED"));
        String amendment = mvc.perform(post("/api/v1/compliance-reports/{id}/amend", id)
                        .header("Authorization", "Bearer " + author).header("Idempotency-Key", "case-amendment-1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":5}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.previousReportId").value(id))
                .andReturn().getResponse().getContentAsString();
        String amendmentId = JSON.readTree(amendment).get("reportId").asString();
        mvc.perform(post("/api/v1/compliance-reports/{id}/amend", id)
                        .header("Authorization", "Bearer " + author).header("Idempotency-Key", "case-amendment-1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":5}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.reportId").value(amendmentId));
        mvc.perform(get("/api/v1/compliance-reports/{id}", id).header("Authorization", "Bearer " + auditor))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("AMENDED"));
    }

    @Test
    void replaysOriginalCreateEvenAfterEditsAndRejectsChangedPayload() throws Exception {
        String author = token("author-2", "SENIOR_INVESTIGATOR");
        String body = """
                {"type":"MONITORING","title":"Original","narrative":"Original narrative with sufficient detail."}
                """;
        String response = mvc.perform(post("/api/v1/compliance-reports").header("Authorization", "Bearer " + author)
                        .header("Idempotency-Key", "report-replay").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = JSON.readTree(response).get("reportId").asString();
        mvc.perform(put("/api/v1/compliance-reports/{id}", id).header("Authorization", "Bearer " + author)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":0,\"title\":\"Updated\",\"narrative\":\"Updated narrative with sufficient detail.\"}"))
                .andExpect(status().isOk());
        String replay = mvc.perform(post("/api/v1/compliance-reports").header("Authorization", "Bearer " + author)
                        .header("Idempotency-Key", "report-replay").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        assertThat(JSON.readTree(replay).get("reportId").asString()).isEqualTo(id);
        mvc.perform(post("/api/v1/compliance-reports").header("Authorization", "Bearer " + author)
                        .header("Idempotency-Key", "report-replay").contentType(MediaType.APPLICATION_JSON)
                        .content(body.replace("Original", "Different")))
                .andExpect(status().isConflict());
    }

    @Test
    void doesNotCreateReportsForOpenCases() throws Exception {
        String author = token("author-3", "SENIOR_INVESTIGATOR");
        doThrow(new ApiException(ErrorCode.CONFLICT, "The linked case must be closed"))
                .when(cases).requireClosed("CASE-OPEN", author);
        mvc.perform(post("/api/v1/compliance-reports").header("Authorization", "Bearer " + author)
                        .header("Idempotency-Key", "open-case").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"REGULATORY","caseId":"CASE-OPEN","title":"Review","narrative":"A detailed synthetic case review."}
                                """))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/v1/compliance-reports")).andExpect(status().isUnauthorized());
    }

    private org.springframework.test.web.servlet.ResultActions transition(String id, String action, String token,
                                                                           int version) throws Exception {
        return mvc.perform(post("/api/v1/compliance-reports/{id}/{action}", id, action)
                .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"version\":" + version + "}"));
    }

    private static String token(String userId, String role) {
        var encoder = new NimbusJwtEncoder(new ImmutableSecret<>(
                new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("fdaml-identity").audience(List.of("fdaml-api"))
                .subject(userId).issuedAt(now).expiresAt(now.plusSeconds(600)).claim("roles", List.of(role)).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
