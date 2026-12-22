package com.fdaml.casemgmt;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Case Management Service: Cases, assignments, investigation notes, evidence, escalation and decisions (§4.5, §8).
 *
 * <p>Phase 0 skeleton. Persistence (Spring Data JPA, Flyway, schema case_db), security and
 * Kafka wiring arrive in the phase that builds this service; see docs/delivery-plan.md.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class CaseManagementServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CaseManagementServiceApplication.class, args);
    }
}
