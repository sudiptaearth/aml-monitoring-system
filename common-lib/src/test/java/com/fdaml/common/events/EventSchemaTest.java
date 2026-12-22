package com.fdaml.common.events;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Guards the JSON contract of the v1 events so that a field rename is caught before it breaks consumers. */
class EventSchemaTest {

    private final JsonMapper mapper = JsonMapper.builder().findAndAddModules().build();

    @Test
    void transactionReceivedEnvelopeHasTheAgreedFields() {
        TransactionReceivedV1 payload = new TransactionReceivedV1("txn-event-90018", "TXN-782910", "CUS-10025",
                Instant.parse("2026-10-24T01:15:00Z"), new BigDecimal("185000.00"), "INR", "TRANSFER", "ONLINE",
                "OUTGOING");

        JsonNode json = mapper.valueToTree(EventEnvelope.wrap(payload, "transaction-service", "corr-1"));

        assertThat(json.get("eventType").asString()).isEqualTo("TransactionReceived");
        assertThat(json.get("schemaVersion").asInt()).isEqualTo(1);
        assertThat(json.get("correlationId").asString()).isEqualTo("corr-1");
        JsonNode body = json.get("payload");
        assertThat(body.propertyNames()).containsExactlyInAnyOrder("sourceEventId", "transactionId", "customerId",
                "transactionTimestamp", "amount", "currency", "transactionType", "channel", "direction");
        assertThat(body.get("amount").decimalValue()).isEqualByComparingTo("185000.00");
    }

    @Test
    void roundTripsAnAlertCreatedEvent() {
        AlertCreatedV1 alert = new AlertCreatedV1("AL-10082", "CUS-10025", java.util.List.of("TXN-782910"), "TM-014",
                2, "HIGH", "ACTIVITY_DEVIATION", Instant.parse("2026-10-24T05:32:15Z"));

        String json = mapper.writeValueAsString(alert);
        AlertCreatedV1 back = mapper.readValue(json, AlertCreatedV1.class);

        assertThat(back).isEqualTo(alert);
        assertThat(back.eventType()).isEqualTo("AlertCreated");
    }
}
