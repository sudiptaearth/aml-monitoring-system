package com.fdaml.reporting;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Compliance Reporting Service: Report drafting, review, approval, submission tracking and amendments (§4.6, §9).
 *
 * <p>Provides dashboard summaries and report workflows.
 */
@SpringBootApplication
public class ComplianceReportingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ComplianceReportingServiceApplication.class, args);
    }
}
