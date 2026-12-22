package com.fdaml.alert.dto;

import com.fdaml.alert.entity.Alert;
import com.fdaml.alert.entity.AlertAction;
import com.fdaml.alert.entity.AlertEvidence;
import com.fdaml.alert.entity.AlertTransaction;
import com.fdaml.alert.rules.AlertAccess;
import com.fdaml.common.audit.Actor;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * An alert with everything needed to explain it (§7 "Alert evidence must include"), what has been done with it, and
 * what this user may do next, so the portal never repeats the permission rules.
 */
public record AlertDetailsDto(AlertDto alert, List<Match> matches, List<Transaction> transactions,
                              List<Action> actions, boolean canAssign, boolean canClose) {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    public static AlertDetailsDto from(Alert alert, List<AlertEvidence> evidence, List<AlertTransaction> transactions,
                                       List<AlertAction> actions, Actor actor) {
        return new AlertDetailsDto(AlertDto.from(alert), evidence.stream().map(Match::from).toList(),
                transactions.stream().map(Transaction::from).toList(),
                actions.stream().map(Action::from).toList(), AlertAccess.canAssign(actor, alert),
                AlertAccess.canClose(actor, alert));
    }

    public record Action(Long id, String action, String detail, String actorName, Instant createdAt) {
        static Action from(AlertAction a) {
            return new Action(a.getId(), a.getAction().name(), a.getDetail(), a.getActorName(), a.getCreatedAt());
        }
    }

    public record Match(String matchId, String triggerTransactionId, String explanation, JsonNode parameters,
                        Instant windowStart, Instant windowEnd, int transactionCount, Instant matchedAt,
                        String correlationId) {

        static Match from(AlertEvidence e) {
            return new Match(e.getMatchId(), e.getTriggerTransactionId(), e.getExplanation(),
                    JSON.readTree(e.getParameters()), e.getWindowStart(), e.getWindowEnd(), e.getTransactionCount(),
                    e.getMatchedAt(), e.getCorrelationId());
        }
    }

    public record Transaction(String transactionId, String sourceEventId, Instant transactionTimestamp,
                              BigDecimal amount, String currency, String transactionType, String channel,
                              String direction) {

        static Transaction from(AlertTransaction t) {
            return new Transaction(t.getTransactionId(), t.getSourceEventId(), t.getEventTime(), t.getAmount(),
                    t.getCurrency(), t.getTransactionType(), t.getChannel(), t.getDirection());
        }
    }
}
