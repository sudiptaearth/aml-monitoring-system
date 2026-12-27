package com.fdaml.casemgmt.controller;

import static com.fdaml.casemgmt.support.TestTokens.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fdaml.casemgmt.repository.EvidenceAccessLogRepository;
import com.fdaml.casemgmt.service.EvidenceObjectStore;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Import(EvidenceFileControllerTest.StoreConfig.class)
class EvidenceFileControllerTest {
    private static final String ANALYST = bearer("USR-101", "AML_ANALYST");
    private static final String OTHER = bearer("USR-199", "AML_ANALYST");
    @Autowired MockMvc mvc;
    @Autowired FakeStore store;
    @Autowired EvidenceAccessLogRepository logs;

    @Test
    void versionsAreStoredPrivatelyVerifiedAndBoundToCasePermissions() throws Exception {
        String created = mvc.perform(post("/api/v1/cases").header("Authorization", ANALYST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Evidence test\",\"priority\":\"HIGH\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(created, "$.summary.caseId");
        long version = ((Number) JsonPath.read(created, "$.summary.version")).longValue();
        String assigned = mvc.perform(post("/api/v1/cases/{id}/assignments", id).header("Authorization", ANALYST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\":\"USR-101\",\"version\":" + version + "}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        version = ((Number) JsonPath.read(assigned, "$.summary.version")).longValue();

        String path = "/api/v1/cases/" + id + "/evidence-files";
        mvc.perform(multipart(path).param("caseVersion", String.valueOf(version)).header("Authorization", ANALYST))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart(path).file(file("../unsafe.txt", "data"))
                        .param("caseVersion", String.valueOf(version)).header("Authorization", ANALYST))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart(path).file(file("empty.txt", ""))
                        .param("caseVersion", String.valueOf(version)).header("Authorization", ANALYST))
                .andExpect(status().isBadRequest());
        MockMultipartFile first = file("first.txt", "first");
        String upload = mvc.perform(multipart(path).file(first).param("caseVersion", String.valueOf(version))
                        .header("Authorization", ANALYST))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.versions[0].version").value(1))
                .andReturn().getResponse().getContentAsString();
        int doc = JsonPath.read(upload, "$.id");
        mvc.perform(multipart(path + "/" + doc + "/versions").file(file("second.txt", "second"))
                        .param("caseVersion", String.valueOf(version)).header("Authorization", ANALYST))
                .andExpect(status().isConflict());
        String updated = mvc.perform(get("/api/v1/cases/{id}", id).header("Authorization", ANALYST))
                .andReturn().getResponse().getContentAsString();
        long newVersion = ((Number) JsonPath.read(updated, "$.summary.version")).longValue();
        mvc.perform(multipart(path + "/" + doc + "/versions").file(file("second.txt", "second"))
                        .param("caseVersion", String.valueOf(newVersion)).header("Authorization", ANALYST))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.versions[0].version").value(2));
        mvc.perform(get(path).header("Authorization", ANALYST))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].versions.length()").value(2));
        String download = path + "/" + doc + "/versions/1";
        mvc.perform(get(download).header("Authorization", OTHER)).andExpect(status().isNotFound());
        mvc.perform(get(download).header("Authorization", ANALYST))
                .andExpect(status().isOk()).andExpect(content().bytes("first".getBytes(StandardCharsets.UTF_8)));
        store.objects.replaceAll((key, bytes) -> "changed".getBytes(StandardCharsets.UTF_8));
        mvc.perform(get(download).header("Authorization", ANALYST)).andExpect(status().isInternalServerError());
        assertThat(logs.count()).isGreaterThanOrEqualTo(5);
    }

    private static MockMultipartFile file(String name, String content) {
        return new MockMultipartFile("file", name, "text/plain", content.getBytes(StandardCharsets.UTF_8));
    }

    static class FakeStore implements EvidenceObjectStore {
        final Map<String, byte[]> objects = new HashMap<>();
        public void put(String key, byte[] bytes) { objects.put(key, bytes); }
        public byte[] get(String key, int maxBytes) { return objects.get(key); }
        public void delete(String key) { objects.remove(key); }
    }

    @TestConfiguration
    static class StoreConfig {
        @Bean FakeStore evidenceObjectStore() { return new FakeStore(); }
    }
}
