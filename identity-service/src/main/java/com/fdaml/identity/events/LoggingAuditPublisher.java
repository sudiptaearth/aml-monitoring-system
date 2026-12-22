package com.fdaml.identity.events;

import com.fdaml.common.events.AuditEventV1;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Used when Kafka is switched off ({@code fdaml.audit.kafka-enabled=false}), e.g. in tests or a bare IDE run. */
@Component
@ConditionalOnProperty(prefix = "fdaml.audit", name = "kafka-enabled", havingValue = "false")
public class LoggingAuditPublisher implements AuditPublisher {

    private static final Logger log = LoggerFactory.getLogger(LoggingAuditPublisher.class);

    @Override
    public void publish(AuditEventV1 event) {
        log.info("Audit (not sent, Kafka disabled): {} {} {}", event.action(), event.actorId(), event.outcome());
    }
}
