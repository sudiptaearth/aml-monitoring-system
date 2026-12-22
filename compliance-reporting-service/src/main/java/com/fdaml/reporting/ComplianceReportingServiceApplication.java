package com.fdaml.reporting;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Compliance Reporting Service: Report drafting, review, approval, submission tracking and amendments (§4.6, §9).
 *
 * <p>Phase 0 skeleton. Persistence (Spring Data JPA, Flyway, schema reporting_db), security and
 * Kafka wiring arrive in the phase that builds this service; see docs/delivery-plan.md.
 */
@SpringBootApplication
public class ComplianceReportingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ComplianceReportingServiceApplication.class, args);
    }
}
