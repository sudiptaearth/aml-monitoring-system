package com.fdaml.identity.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fdaml.common.events.AuditEventV1;
import com.fdaml.identity.entity.UserStatus;
import com.fdaml.identity.events.CapturingAuditPublisher;
import org.springframework.context.annotation.Import;
import com.fdaml.identity.repository.UserAccountRepository;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Import(CapturingAuditPublisher.Config.class)
class AuthControllerTest {

    private static final String PASSWORD = "Test@Pass1";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserAccountRepository users;

    @Autowired
    private CapturingAuditPublisher audit;

    private java.util.List<String> actionsFor(String userId) {
        return audit.events().stream().filter(e -> userId.equals(e.actorId())).map(AuditEventV1::action).toList();
    }

    private MvcResult login(String username, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andReturn();
    }

    private static Cookie cookie(MvcResult result, String name) {
        return result.getResponse().getCookie(name);
    }

    @Test
    void seededAnalystCanLogInAndReadProfile() throws Exception {
        MvcResult result = login("analyst", PASSWORD);
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        String body = result.getResponse().getContentAsString();
        assertThat((String) JsonPath.read(body, "$.tokenType")).isEqualTo("Bearer");
        assertThat((String) JsonPath.read(body, "$.user.username")).isEqualTo("analyst");
        assertThat(JsonPath.<java.util.List<String>>read(body, "$.user.roles")).containsExactly("AML_ANALYST");
        assertThat(body).doesNotContain("passwordHash").doesNotContain(PASSWORD);

        Cookie refresh = cookie(result, "fdaml_refresh");
        assertThat(refresh.isHttpOnly()).isTrue();
        assertThat(refresh.getPath()).isEqualTo("/api/v1/auth");
        assertThat(cookie(result, "XSRF-TOKEN").isHttpOnly()).isFalse();

        String token = JsonPath.read(body, "$.accessToken");
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("USR-101"))
                .andExpect(jsonPath("$.displayName").value("Arjun Analyst"));
    }

    @Test
    void wrongPasswordAndUnknownUserGiveTheSame401() throws Exception {
        MvcResult wrong = login("auditor", "nope");
        MvcResult unknown = login("nobody", "nope");
        assertThat(wrong.getResponse().getStatus()).isEqualTo(401);
        assertThat(unknown.getResponse().getStatus()).isEqualTo(401);
        assertThat((String) JsonPath.read(wrong.getResponse().getContentAsString(), "$.code"))
                .isEqualTo("INVALID_CREDENTIALS");
        assertThat((String) JsonPath.read(unknown.getResponse().getContentAsString(), "$.code"))
                .isEqualTo("INVALID_CREDENTIALS");
    }

    @Test
    void fiveWrongPasswordsLockTheAccount() throws Exception {
        for (int i = 0; i < 5; i++) {
            login("viewer", "wrong-" + i);
        }
        assertThat(users.findByUsername("viewer").orElseThrow().getStatus()).isEqualTo(UserStatus.LOCKED);
        assertThat(login("viewer", PASSWORD).getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void meWithoutTokenIs401InErrorShape() throws Exception {
        mvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void forgedTokenIsRejected() throws Exception {
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer eyJhbGciOiJIUzI1NiJ9.e30.abc"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshRotatesTokenAndReuseRevokesTheSession() throws Exception {
        MvcResult first = login("investigator", PASSWORD);
        Cookie refresh1 = cookie(first, "fdaml_refresh");
        Cookie xsrf = cookie(first, "XSRF-TOKEN");

        MvcResult second = mvc.perform(post("/api/v1/auth/refresh").cookie(refresh1, xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();
        Cookie refresh2 = cookie(second, "fdaml_refresh");
        Cookie xsrf2 = cookie(second, "XSRF-TOKEN");
        assertThat(refresh2.getValue()).isNotEqualTo(refresh1.getValue());

        // Replaying the first (already used) token is treated as theft: 401 and the session is revoked...
        mvc.perform(post("/api/v1/auth/refresh").cookie(refresh1, xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isUnauthorized());
        // ...so even the newest token no longer works.
        mvc.perform(post("/api/v1/auth/refresh").cookie(refresh2, xsrf2).header("X-XSRF-TOKEN", xsrf2.getValue()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshWithoutCsrfHeaderIs403() throws Exception {
        MvcResult first = login("mlro", PASSWORD);
        mvc.perform(post("/api/v1/auth/refresh").cookie(cookie(first, "fdaml_refresh"), cookie(first, "XSRF-TOKEN")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_TOKEN_INVALID"));
    }

    @Test
    void logoutRevokesRefreshToken() throws Exception {
        MvcResult first = login("admin", PASSWORD);
        Cookie refresh = cookie(first, "fdaml_refresh");
        Cookie xsrf = cookie(first, "XSRF-TOKEN");
        mvc.perform(post("/api/v1/auth/logout").cookie(refresh, xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/refresh").cookie(refresh, xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginSuccessFailureLockAndLogoutAreAudited() throws Exception {
        login("auditor", PASSWORD);
        assertThat(actionsFor("USR-105")).contains("LOGIN_SUCCEEDED");

        login("auditor", "wrong");
        AuditEventV1 failed = audit.events().stream()
                .filter(e -> "USR-105".equals(e.actorId()) && "LOGIN_FAILED".equals(e.action()))
                .findFirst().orElseThrow();
        assertThat(failed.outcome()).isEqualTo("FAILURE");
        assertThat(failed.reasonCode()).isEqualTo("BAD_PASSWORD");
        assertThat(failed.actorRole()).isEqualTo("AUDITOR");
        assertThat(failed.toString()).doesNotContain(PASSWORD).doesNotContain("wrong");

        login("nobody-here", "x");
        assertThat(audit.events()).anyMatch(e -> "UNKNOWN".equals(e.actorId()) && "UNKNOWN_USER".equals(e.reasonCode()));
        assertThat(audit.events()).noneMatch(e -> e.toString().contains("nobody-here"));

        MvcResult ok = login("investigator", PASSWORD);
        Cookie xsrf = cookie(ok, "XSRF-TOKEN");
        mvc.perform(post("/api/v1/auth/logout").cookie(cookie(ok, "fdaml_refresh"), xsrf)
                .header("X-XSRF-TOKEN", xsrf.getValue())).andExpect(status().isNoContent());
        assertThat(actionsFor("USR-102")).contains("LOGOUT");
    }

    @Test
    void lockingAnAccountIsAudited() throws Exception {
        for (int i = 0; i < 5; i++) {
            login("fraud", "bad-" + i);
        }
        assertThat(actionsFor("USR-104")).containsOnlyOnce("ACCOUNT_LOCKED");
    }

    @Test
    void refreshWithNoSessionCookieIs401() throws Exception {
        mvc.perform(post("/api/v1/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void blankLoginIs400() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }
}
