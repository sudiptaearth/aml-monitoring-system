package com.fdaml.casemgmt.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.fdaml.casemgmt.service.EvidenceObjectStore;
import com.fdaml.casemgmt.service.LocalEvidenceObjectStore;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class EvidenceStorageConfigTest {
    @TempDir Path temp;
    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withUserConfiguration(EvidenceStorageConfig.class);

    @Test
    void localStorageCanBeSelectedWithoutS3Credentials() {
        context.withPropertyValues("fdaml.evidence.storage.enabled=true",
                        "fdaml.evidence.storage.type=local",
                        "fdaml.evidence.storage.local-path=" + temp.resolve("local"),
                        "fdaml.evidence.storage.bucket=")
                .run(result -> {
                    assertThat(result).hasNotFailed();
                    assertThat(result).hasSingleBean(EvidenceObjectStore.class);
                    assertThat(result.getBean(EvidenceObjectStore.class)).isInstanceOf(LocalEvidenceObjectStore.class);
                });
    }

    @Test
    void unknownStorageTypeFailsInsteadOfSilentlyDisablingStorage() {
        context.withPropertyValues("fdaml.evidence.storage.enabled=true",
                        "fdaml.evidence.storage.type=unknown",
                        "fdaml.evidence.storage.local-path=", "fdaml.evidence.storage.bucket=")
                .run(result -> assertThat(result).hasFailed());
    }

    @Test
    void disabledStorageCreatesNoStore() {
        context.withPropertyValues("fdaml.evidence.storage.enabled=false")
                .run(result -> assertThat(result).doesNotHaveBean(EvidenceObjectStore.class));
    }
}
