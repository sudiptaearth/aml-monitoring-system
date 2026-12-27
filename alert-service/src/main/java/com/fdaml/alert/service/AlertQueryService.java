package com.fdaml.alert.service;

import com.fdaml.alert.dto.AlertDetailsDto;
import com.fdaml.alert.dto.AlertAnalytics;
import com.fdaml.alert.dto.AlertDto;
import com.fdaml.alert.dto.AlertSearchCriteria;
import com.fdaml.alert.dto.AlertSummary;
import com.fdaml.alert.dto.PageResponse;
import com.fdaml.alert.entity.Alert;
import com.fdaml.alert.entity.AlertStatus;
import com.fdaml.alert.entity.Severity;
import com.fdaml.alert.repository.AlertActionRepository;
import com.fdaml.alert.repository.AlertEvidenceRepository;
import com.fdaml.alert.repository.AlertRepository;
import com.fdaml.alert.repository.AlertTransactionRepository;
import com.fdaml.common.audit.Actor;
import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import jakarta.persistence.criteria.Predicate;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlertQueryService {

    private static final int MAX_PAGE_SIZE = 100;
    /** API sort names to entity fields; anything else falls back to most severe, then most recent activity. */
    private static final Map<String, String> SORTABLE = Map.of("alertId", "id", "severity", "severityRank",
            "customerId", "customerId", "lastActivityAt", "lastActivityAt", "createdAt", "createdAt");

    private final AlertRepository alerts;
    private final AlertEvidenceRepository evidence;
    private final AlertTransactionRepository transactions;
    private final AlertActionRepository actions;
    private final Clock clock;

    public AlertQueryService(AlertRepository alerts, AlertEvidenceRepository evidence,
                             AlertTransactionRepository transactions, AlertActionRepository actions, Clock clock) {
        this.alerts = alerts;
        this.evidence = evidence;
        this.transactions = transactions;
        this.actions = actions;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<AlertDto> search(Actor actor, AlertSearchCriteria c, int page, int size, String sort) {
        if (c.createdFrom() != null && c.createdTo() != null && c.createdFrom().isAfter(c.createdTo())) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "createdFrom must not be after createdTo");
        }
        Specification<Alert> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (notBlank(c.severity())) {
                p.add(cb.equal(root.get("severity"), parse(Severity.class, "severity", c.severity())));
            }
            if ("OPEN".equalsIgnoreCase(c.status())) {
                p.add(root.get("status").in(AlertStatus.OPEN));
            } else if (notBlank(c.status())) {
                p.add(cb.equal(root.get("status"), parse(AlertStatus.class, "status", c.status())));
            }
            if (notBlank(c.ruleCode())) {
                p.add(cb.equal(root.get("ruleCode"), c.ruleCode().trim().toUpperCase(Locale.ROOT)));
            }
            if (notBlank(c.customerId())) {
                p.add(cb.equal(root.get("customerId"), c.customerId().trim()));
            }
            if ("unassigned".equals(c.assignee())) {
                p.add(cb.isNull(root.get("assignee")));
            } else if (notBlank(c.assignee())) {
                String assignee = c.assignee().trim();
                p.add(cb.equal(root.get("assignee"), "me".equals(assignee) ? actor.userId() : assignee));
            }
            if (c.createdFrom() != null) {
                p.add(cb.greaterThanOrEqualTo(root.get("createdAt"),
                        c.createdFrom().atStartOfDay().toInstant(ZoneOffset.UTC)));
            }
            if (c.createdTo() != null) {
                p.add(cb.lessThan(root.get("createdAt"),
                        c.createdTo().plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC)));
            }
            return cb.and(p.toArray(Predicate[]::new));
        };
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), sort(sort));
        return PageResponse.of(alerts.findAll(spec, pageable).map(AlertDto::from));
    }

    @Transactional(readOnly = true)
    public AlertDetailsDto get(Actor actor, String alertId) {
        Alert alert = Alert.databaseId(alertId).flatMap(alerts::findById)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        return AlertDetailsDto.from(alert, evidence.findByAlertIdOrderByWindowEndDescIdDesc(alert.getId()),
                transactions.findByAlertIdOrderByEventTimeAscIdAsc(alert.getId()),
                actions.findByAlertIdOrderById(alert.getId()), actor);
    }

    @Transactional(readOnly = true)
    public AlertSummary summary() {
        Map<String, Long> openBySeverity = new LinkedHashMap<>();
        for (Severity s : List.of(Severity.CRITICAL, Severity.HIGH, Severity.MEDIUM, Severity.INFORMATIONAL)) {
            openBySeverity.put(s.name(), 0L);
        }
        long total = 0;
        long open = 0;
        long linked = 0;
        for (AlertRepository.StatusCount c : alerts.countByStatusAndSeverity()) {
            total += c.getTotal();
            if (AlertStatus.OPEN.contains(c.getStatus())) {
                open += c.getTotal();
                openBySeverity.merge(c.getSeverity().name(), c.getTotal(), Long::sum);
            }
            if (c.getStatus() == AlertStatus.LINKED_TO_CASE) {
                linked += c.getTotal();
            }
        }
        // An alert that already has a case is being worked there, so it does not count as waiting for an owner.
        long unassigned = alerts.countByStatusInAndAssigneeIsNull(EnumSet.of(AlertStatus.NEW, AlertStatus.ESCALATED));
        return new AlertSummary(total, open, unassigned, linked, total - open, openBySeverity);
    }

    @Transactional(readOnly = true)
    public AlertAnalytics analytics() {
        Instant asOf = clock.instant();
        LocalDate today = asOf.atZone(ZoneOffset.UTC).toLocalDate();
        List<AlertAnalytics.Daily> daily = new ArrayList<>();
        for (int offset = 29; offset >= 0; offset--) {
            LocalDate date = today.minusDays(offset);
            Instant start = date.atStartOfDay().toInstant(ZoneOffset.UTC);
            Instant end = date.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
            daily.add(new AlertAnalytics.Daily(date, alerts.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(start, end)));
        }
        return new AlertAnalytics(asOf, daily);
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String name, String value) {
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED,
                    name + " must be one of " + Arrays.toString(type.getEnumConstants()));
        }
    }

    private static Sort sort(String param) {
        Sort tieBreak = Sort.by(Sort.Order.desc("lastActivityAt"), Sort.Order.desc("id"));
        String[] parts = param == null ? new String[0] : param.split(",");
        String field = parts.length == 0 ? null : SORTABLE.get(parts[0].trim());
        if (field == null) {
            return Sort.by(Sort.Order.desc("severityRank")).and(tieBreak);
        }
        boolean asc = parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim());
        return Sort.by(asc ? Sort.Order.asc(field) : Sort.Order.desc(field)).and(tieBreak);
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
