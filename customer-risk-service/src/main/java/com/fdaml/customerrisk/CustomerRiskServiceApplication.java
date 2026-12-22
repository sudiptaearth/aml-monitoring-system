package com.fdaml.customerrisk;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Customer Risk Service: Customer profiles, risk factors, versioned weighted scoring and review workflow (§4.1, §5).
 *
 * <p>Phase 0 skeleton. Persistence (Spring Data JPA, Flyway, schema customer_risk_db), security and
 * Kafka wiring arrive in the phase that builds this service; see docs/delivery-plan.md.
 */
@SpringBootApplication
public class CustomerRiskServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CustomerRiskServiceApplication.class, args);
    }
}
