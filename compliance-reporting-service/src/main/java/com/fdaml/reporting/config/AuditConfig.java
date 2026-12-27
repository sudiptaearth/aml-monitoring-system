package com.fdaml.reporting.config;

import com.fdaml.common.audit.AuditTrail;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;

@Configuration
public class AuditConfig {
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    AuditTrail auditTrail(KafkaTemplate<String, String> kafka, Clock clock,
                          @Value("${spring.application.name}") String service,
                          @Value("${fdaml.audit.kafka-enabled:true}") boolean kafkaEnabled) {
        return kafkaEnabled ? AuditTrail.overKafka(kafka, service, clock) : AuditTrail.loggingOnly(clock);
    }
}
