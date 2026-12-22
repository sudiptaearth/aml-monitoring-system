package com.fdaml.audit;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Audit Service: Append-only audit trail, integrity checks and audit search (§4.7, §10).
 *
 * <p>Phase 0 skeleton. Persistence (Spring Data JPA, Flyway, schema audit_db), security and
 * Kafka wiring arrive in the phase that builds this service; see docs/delivery-plan.md.
 */
@SpringBootApplication
public class AuditServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuditServiceApplication.class, args);
    }
}
