package com.fdaml.monitoring.events;

import com.fdaml.common.events.EventEnvelope;
import com.fdaml.common.events.Topics;
import com.fdaml.common.events.TransactionMonitoredV1;
import com.fdaml.monitoring.entity.MonitoringResult;
import com.fdaml.monitoring.repository.MonitoringResultRepository;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Announces every stored monitoring result as {@code TransactionMonitored} v1. It reads the results that have not been
 * announced yet, so nothing is lost while the broker is down. A result can be announced twice; consumers must accept
 * that.
 */
@Component
@EnableScheduling
@ConditionalOnProperty(prefix = "fdaml.monitoring", name = "kafka-enabled", havingValue = "true", matchIfMissing = true)
public class MonitoringResultRelay {

    private static final Logger log = LoggerFactory.getLogger(MonitoringResultRelay.class);
    private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules().build();

    private final MonitoringResultRepository results;
    private final KafkaTemplate<String, String> kafka;
    private final Clock clock;

    public MonitoringResultRelay(MonitoringResultRepository results, KafkaTemplate<String, String> kafka, Clock clock) {
        this.results = results;
        this.kafka = kafka;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 1000)
    public void announce() {
        try {
            List<MonitoringResult> batch = results.findFirst500ByAnnouncedAtIsNullOrderById();
            while (!batch.isEmpty()) {
                send(batch);
                results.markAnnounced(batch.stream().map(MonitoringResult::getId).toList(), clock.instant());
                batch = results.findFirst500ByAnnouncedAtIsNullOrderById();
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (Exception ex) {
            log.warn("Monitoring results not announced, will try again: {}", ex.toString());
        }
    }

    private void send(List<MonitoringResult> batch) throws Exception {
        List<CompletableFuture<?>> sent = new ArrayList<>();
        for (MonitoringResult r : batch) {
            var event = new TransactionMonitoredV1(r.getTransactionId(), r.getOutcome(), r.getEvaluatedAt());
            sent.add(kafka.send(Topics.TRANSACTIONS_MONITORED, r.getTransactionId(), JSON.writeValueAsString(
                    EventEnvelope.wrap(event, RuleMatchPublisher.PRODUCER, r.getCorrelationId()))));
        }
        CompletableFuture.allOf(sent.toArray(CompletableFuture[]::new)).get(30, TimeUnit.SECONDS);
    }
}
