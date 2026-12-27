package com.fdaml.casemgmt.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalEvidenceObjectStoreTest {
    @TempDir Path temp;

    @Test
    void storesBytesPrivatelyWithoutOverwritingAndSurvivesReopening() {
        String path = temp.resolve("private-evidence").toString();
        String key = "evidence/" + UUID.randomUUID();
        byte[] content = "test evidence".getBytes(StandardCharsets.UTF_8);
        LocalEvidenceObjectStore store = new LocalEvidenceObjectStore(path);
        store.put(key, content);
        assertThat(new LocalEvidenceObjectStore(path).get(key, 100)).isEqualTo(content);
        assertThat(store.get(key, 4)).hasSize(5);
        assertThatThrownBy(() -> store.put(key, "replacement".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.DEPENDENCY_UNAVAILABLE));
        assertThat(store.get(key, 100)).isEqualTo(content);
        store.delete(key);
        assertThatThrownBy(() -> store.get(key, 100)).isInstanceOf(ApiException.class);
    }

    @Test
    void rejectsTraversalAndUnsafeExistingDirectories() throws Exception {
        LocalEvidenceObjectStore store = new LocalEvidenceObjectStore(temp.resolve("safe").toString());
        assertThatThrownBy(() -> store.get("evidence/../../other", 100))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LocalEvidenceObjectStore("relative-path"))
                .isInstanceOf(IllegalStateException.class);
        if (Files.getFileStore(temp).supportsFileAttributeView("posix")) {
            Path unsafe = Files.createDirectory(temp.resolve("unsafe"));
            Files.setPosixFilePermissions(unsafe, PosixFilePermissions.fromString("rwxr-xr-x"));
            assertThatThrownBy(() -> new LocalEvidenceObjectStore(unsafe.toString()))
                    .isInstanceOf(IllegalStateException.class);
        }
    }
}
