package com.fdaml.monitoring;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Monitoring Engine: Versioned monitoring rules, rule governance, evaluation and monitoring results (§4.3, §4.4, §7).
 *
 * <p>Phase 0 skeleton. Persistence (Spring Data JPA, Flyway, schema monitoring_db), security and
 * Kafka wiring arrive in the phase that builds this service; see docs/delivery-plan.md.
 */
@SpringBootApplication
public class MonitoringServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(MonitoringServiceApplication.class, args);
    }
}
