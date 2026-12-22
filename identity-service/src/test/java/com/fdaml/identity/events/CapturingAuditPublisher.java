package com.fdaml.identity.events;

import com.fdaml.common.events.AuditEventV1;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Test double that keeps every published audit event in memory. */
public class CapturingAuditPublisher implements AuditPublisher {

    private final List<AuditEventV1> events = new CopyOnWriteArrayList<>();

    @Override
    public void publish(AuditEventV1 event) {
        events.add(event);
    }

    public List<AuditEventV1> events() {
        return events;
    }

    public void clear() {
        events.clear();
    }

    @TestConfiguration
    public static class Config {
        @Bean
        @Primary
        CapturingAuditPublisher capturingAuditPublisher() {
            return new CapturingAuditPublisher();
        }
    }
}
