package com.fdaml.casemgmt.events;

import com.fdaml.common.events.DomainEvent;
import com.fdaml.common.events.EventEnvelope;
import com.fdaml.common.events.Topics;
import com.fdaml.common.web.CorrelationId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tells other services what happened to a case, on {@link Topics#CASES_STATUS_CHANGED}, after the database commit and
 * keyed by case id so one case's events stay in order. The alert service uses them to show and follow the linked case.
 * Best effort, like the audit events: a broker outage is logged and does not block case work.
 */
@Component
public class CaseEvents {

    private static final Logger log = LoggerFactory.getLogger(CaseEvents.class);
    private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules().build();
    private static final String PRODUCER = "case-management-service";

    private final ApplicationEventPublisher events;
    private final KafkaTemplate<String, String> kafka;
    private final boolean kafkaEnabled;

    public CaseEvents(ApplicationEventPublisher events, KafkaTemplate<String, String> kafka,
                      @Value("${fdaml.cases.kafka-enabled:true}") boolean kafkaEnabled) {
        this.events = events;
        this.kafka = kafka;
        this.kafkaEnabled = kafkaEnabled;
    }

    /** Call inside the transaction that makes the change. */
    public void raise(String caseId, DomainEvent event) {
        events.publishEvent(new Raised(caseId, event));
    }

    @TransactionalEventListener
    void onCommitted(Raised raised) {
        if (!kafkaEnabled) {
            return;
        }
        String type = raised.event().eventType();
        try {
            String json = JSON.writeValueAsString(
                    EventEnvelope.wrap(raised.event(), PRODUCER, MDC.get(CorrelationId.MDC_KEY)));
            kafka.send(Topics.CASES_STATUS_CHANGED, raised.caseId(), json).whenComplete((ok, ex) -> {
                if (ex != null) {
                    log.warn("{} for {} not delivered: {}", type, raised.caseId(), ex.getMessage());
                }
            });
        } catch (RuntimeException ex) {
            log.warn("{} for {} not sent: {}", type, raised.caseId(), ex.getMessage());
        }
    }

    public record Raised(String caseId, DomainEvent event) {
    }
}
