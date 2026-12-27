package com.fdaml.casemgmt.controller;

import static com.fdaml.casemgmt.support.TestTokens.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fdaml.casemgmt.service.EvidenceObjectStore;
import com.fdaml.casemgmt.service.LocalEvidenceObjectStore;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class EvidenceLocalStorageControllerTest {
    private static final String ANALYST = bearer("USR-101", "AML_ANALYST");
    private static final String OTHER = bearer("USR-199", "AML_ANALYST");
    @TempDir static Path temp;
    @Autowired MockMvc mvc;
    @Autowired EvidenceObjectStore store;

    @DynamicPropertySource
    static void storageProperties(DynamicPropertyRegistry properties) {
        properties.add("fdaml.evidence.storage.enabled", () -> "true");
        properties.add("fdaml.evidence.storage.type", () -> "local");
        properties.add("fdaml.evidence.storage.local-path", () -> temp.resolve("evidence").toString());
    }

    @Test
    void uploadAndDownloadUseRealLocalFilesAndEnforceCaseAccess() throws Exception {
        assertThat(store).isInstanceOf(LocalEvidenceObjectStore.class);
        String created = mvc.perform(post("/api/v1/cases").header("Authorization", ANALYST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Local evidence\",\"priority\":\"HIGH\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String caseId = JsonPath.read(created, "$.summary.caseId");
        long version = ((Number) JsonPath.read(created, "$.summary.version")).longValue();
        String assigned = mvc.perform(post("/api/v1/cases/{id}/assignments", caseId)
                        .header("Authorization", ANALYST).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\":\"USR-101\",\"version\":" + version + "}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        version = ((Number) JsonPath.read(assigned, "$.summary.version")).longValue();
        String path = "/api/v1/cases/" + caseId + "/evidence-files";
        byte[] content = "synthetic evidence".getBytes(StandardCharsets.UTF_8);
        String uploaded = mvc.perform(multipart(path).file(new MockMultipartFile("file", "test.txt",
                                "text/plain", content)).param("caseVersion", String.valueOf(version))
                        .header("Authorization", ANALYST))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.versions[0].version").value(1))
                .andReturn().getResponse().getContentAsString();
        int document = JsonPath.read(uploaded, "$.id");
        String url = path + "/" + document + "/versions/1";
        mvc.perform(get(url).header("Authorization", OTHER)).andExpect(status().isNotFound());
        mvc.perform(get(url).header("Authorization", ANALYST)).andExpect(status().isOk())
                .andExpect(content().bytes(content));
    }
}
