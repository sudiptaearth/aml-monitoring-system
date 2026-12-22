package com.fdaml.identity;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Identity Service: Authentication, JWT issue/refresh/logout, users, roles and permissions (§4.8, §16).
 *
 * <p>Phase 0 skeleton. Persistence (Spring Data JPA, Flyway, schema identity_db), security and
 * Kafka wiring arrive in the phase that builds this service; see docs/delivery-plan.md.
 */
@SpringBootApplication
public class IdentityServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(IdentityServiceApplication.class, args);
    }
}
