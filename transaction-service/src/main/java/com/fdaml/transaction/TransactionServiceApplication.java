package com.fdaml.transaction;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Transaction Service: Transaction ingestion, validation, normalisation, deduplication and quarantine (§4.2, §6).
 *
 * <p>Phase 0 skeleton. Persistence (Spring Data JPA, Flyway, schema transaction_db), security and
 * Kafka wiring arrive in the phase that builds this service; see docs/delivery-plan.md.
 */
@SpringBootApplication
public class TransactionServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TransactionServiceApplication.class, args);
    }
}
