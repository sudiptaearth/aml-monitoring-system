package com.fdaml.monitoring.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

/**
 * Keeps retrying a failed message (1 s, doubling up to 30 s) instead of dropping it after a few attempts, because a
 * dropped transaction would be one nobody monitored. Each failure is logged. Phase 6 adds a dead-letter topic.
 */
@Configuration
public class KafkaRetryConfig {

    @Bean
    DefaultErrorHandler kafkaErrorHandler() {
        ExponentialBackOff backOff = new ExponentialBackOff(1_000, 2.0);
        backOff.setMaxInterval(30_000);
        return new DefaultErrorHandler(backOff);
    }
}
