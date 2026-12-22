package com.fdaml.audit.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fdaml.audit.repository.AuditEventRepository;
import com.fdaml.common.events.AuditEventV1;
import com.fdaml.common.events.EventEnvelope;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class AuditRecorderTest {

    @Autowired
    private AuditRecorder recorder;

    @Autowired
    private AuditEventRepository repository;

    @Autowired
    private AuditIntegrityService integrity;

    @Autowired
    private JdbcTemplate jdbc;

    private static EventEnvelope<AuditEventV1> event(String actor, String action) {
        return EventEnvelope.wrap(new AuditEventV1(actor, "AML_ANALYST", action, "USER", actor, Instant.now(),
                "corr-1", "SUCCESS", null), "identity-service", "corr-1");
    }

    @Test
    void replayedEventIsStoredOnce() {
        EventEnvelope<AuditEventV1> e = event("USR-1", "LOGIN_SUCCEEDED");
        assertThat(recorder.record(e)).isTrue();
        assertThat(recorder.record(e)).isFalse();
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void chainVerifiesAndDetectsTampering() {
        recorder.record(event("USR-1", "LOGIN_SUCCEEDED"));
        recorder.record(event("USR-2", "LOGIN_FAILED"));
        recorder.record(event("USR-3", "LOGOUT"));
        assertThat(integrity.verify("USR-9").isValid()).isTrue();

        // Someone edits a row directly in the database, bypassing the service.
        jdbc.update("update audit_events set outcome = 'FAILURE' where actor_id = 'USR-2'");
        var check = integrity.verify("USR-9");
        assertThat(check.isValid()).isFalse();
        assertThat(check.getEventsChecked()).isEqualTo(3);
        assertThat(check.getFirstInvalidId()).startsWith("AUD-");
    }

    @Test
    void deletingARowBreaksTheChain() {
        recorder.record(event("USR-1", "A"));
        recorder.record(event("USR-2", "B"));
        recorder.record(event("USR-3", "C"));
        jdbc.update("delete from audit_events where actor_id = 'USR-2'");
        assertThat(integrity.verify("USR-9").isValid()).isFalse();
    }
}
