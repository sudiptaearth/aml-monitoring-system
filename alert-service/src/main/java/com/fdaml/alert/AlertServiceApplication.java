package com.fdaml.alert;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Alert Service: Alerts, evidence, deduplication, prioritisation and analyst dispositions (§7).
 *
 * <p>Phase 0 skeleton. Persistence (Spring Data JPA, Flyway, schema alert_db), security and
 * Kafka wiring arrive in the phase that builds this service; see docs/delivery-plan.md.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class AlertServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AlertServiceApplication.class, args);
    }
}
