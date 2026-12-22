package com.fdaml.identity.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fdaml.identity.events.CapturingAuditPublisher;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Import(CapturingAuditPublisher.Config.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class UserAdminControllerTest {

    private static final String PASSWORD = "Test@Pass1";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CapturingAuditPublisher audit;

    private MvcResult login(String username) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}")).andReturn();
    }

    private String bearer(String username) throws Exception {
        return "Bearer " + JsonPath.read(login(username).getResponse().getContentAsString(), "$.accessToken");
    }

    @Test
    void adminListsUsersAndRolesWithoutSecrets() throws Exception {
        String auth = bearer("admin");
        mvc.perform(get("/api/v1/users").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(7))
                .andExpect(jsonPath("$[?(@.username=='analyst')].roles[0]").value("AML_ANALYST"))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
        mvc.perform(get("/api/v1/roles").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(7));
    }

    @Test
    void analystCannotManageRoles() throws Exception {
        String auth = bearer("analyst");
        mvc.perform(get("/api/v1/users").header("Authorization", auth)).andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/users/USR-102/roles").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"COMPLIANCE_ADMIN\"],\"reasonCode\":\"MOVER\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void roleChangeIsAppliedAuditedAndEndsTheUsersSessions() throws Exception {
        MvcResult analystLogin = login("analyst");
        Cookie refresh = analystLogin.getResponse().getCookie("fdaml_refresh");
        Cookie xsrf = analystLogin.getResponse().getCookie("XSRF-TOKEN");

        mvc.perform(put("/api/v1/users/USR-101/roles").header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"AML_ANALYST\",\"FRAUD_ANALYST\"],\"reasonCode\":\"MOVER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles.length()").value(2));

        assertThat(audit.events()).anyMatch(e -> e.action().equals("USER_ROLES_CHANGED")
                && e.actorId().equals("USR-001") && e.entityId().equals("USR-101")
                && e.reasonCode().equals("MOVER"));

        // The analyst's old session can no longer refresh; the next sign-in carries both roles.
        mvc.perform(post("/api/v1/auth/refresh").cookie(refresh, xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isUnauthorized());
        assertThat(JsonPath.<java.util.List<String>>read(login("analyst").getResponse().getContentAsString(),
                "$.user.roles")).containsExactly("AML_ANALYST", "FRAUD_ANALYST");
    }

    @Test
    void adminCanUnlockALockedUser() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"username\":\"viewer\",\"password\":\"bad\"}"));
        }
        assertThat(login("viewer").getResponse().getStatus()).isEqualTo(401);
        mvc.perform(put("/api/v1/users/USR-106/status").header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\",\"reasonCode\":\"UNLOCK_REQUEST\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.failedLoginCount").value(0));
        assertThat(login("viewer").getResponse().getStatus()).isEqualTo(200);
        assertThat(audit.events()).anyMatch(e -> e.action().equals("USER_STATUS_CHANGED")
                && "UNLOCK_REQUEST:ACTIVE".equals(e.reasonCode()));
    }

    @Test
    void adminCannotChangeOwnAccessAndTheAttemptIsAudited() throws Exception {
        mvc.perform(put("/api/v1/users/USR-001/status").header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DISABLED\",\"reasonCode\":\"CORRECTION\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));
        assertThat(audit.events()).anyMatch(e -> "DENIED".equals(e.outcome())
                && "SELF_CHANGE_NOT_ALLOWED".equals(e.reasonCode()));
    }

    @Test
    void unknownRoleOrMissingReasonIs400AndUnknownUserIs404() throws Exception {
        String auth = bearer("admin");
        mvc.perform(put("/api/v1/users/USR-101/roles").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"roles\":[\"SUPERUSER\"],\"reasonCode\":\"MOVER\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/users/USR-101/roles").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"roles\":[\"AUDITOR\"]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/users/USR-999/roles").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"roles\":[\"AUDITOR\"],\"reasonCode\":\"MOVER\"}"))
                .andExpect(status().isNotFound());
    }
}
