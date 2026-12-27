package com.fdaml.monitoring.service;

import com.fdaml.common.audit.Actor;
import com.fdaml.common.audit.AuditTrail;
import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.common.events.CustomerRiskPolicy;
import com.fdaml.monitoring.dto.ProposeRuleChangeRequest;
import com.fdaml.monitoring.dto.CreateRuleRequest;
import com.fdaml.monitoring.dto.RuleDto;
import com.fdaml.monitoring.entity.MonitoringRule;
import com.fdaml.monitoring.entity.RuleStatus;
import com.fdaml.monitoring.entity.RuleVersion;
import com.fdaml.monitoring.repository.RuleVersionRepository;
import com.fdaml.monitoring.repository.MonitoringRuleRepository;
import com.fdaml.monitoring.rules.RuleChangeValidator;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Changes a rule's thresholds in two steps by two people (§7, maker-checker): one proposes a new version, another
 * approves or rejects it. An approved version applies to transactions dated from that day (UTC); the version before it
 * still applies to older ones, so a transaction that arrives late is judged by the rule of its own day.
 */
@Service
public class RuleChangeService {

    private static final String ENTITY = "RULE";
    private static final String DECISION = "RULE_VERSION_ACTIVATED";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final RuleVersionRepository rules;
    private final MonitoringRuleRepository ruleDefinitions;
    private final AuditTrail audit;
    private final Clock clock;

    public RuleChangeService(RuleVersionRepository rules, MonitoringRuleRepository ruleDefinitions,
                             AuditTrail audit, Clock clock) {
        this.rules = rules;
        this.ruleDefinitions = ruleDefinitions;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public RuleDto create(Actor actor, CreateRuleRequest request) {
        String code = request.ruleCode().trim();
        if (CustomerRiskPolicy.RULE_CODE.equalsIgnoreCase(code)) {
            throw new ApiException(ErrorCode.CONFLICT, "This rule code is reserved for customer risk screening");
        }
        if (ruleDefinitions.existsByRuleCode(code)) {
            throw new ApiException(ErrorCode.CONFLICT, "The rule code already exists");
        }
        List<RuleVersion> templates = rules.findTemplates(request.ruleType(), RuleStatus.ACTIVE, PageRequest.of(0, 1));
        if (templates.isEmpty()) {
            throw new ApiException(ErrorCode.CONFLICT, "No active parameter template exists for this rule type");
        }
        RuleChangeValidator.validate(JSON.readTree(templates.getFirst().getParameters()), request.parameters())
                .ifPresent(problem -> { throw new ApiException(ErrorCode.VALIDATION_FAILED, problem); });
        MonitoringRule rule;
        try {
            rule = ruleDefinitions.saveAndFlush(new MonitoringRule(code, request.ruleName().trim(),
                    request.description().trim(), request.ruleType()));
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(ErrorCode.CONFLICT, "The rule code already exists");
        }
        RuleVersion draft = rules.save(new RuleVersion(rule, request.severity(),
                JSON.writeValueAsString(request.parameters()), request.reason().trim(), actor.userId(), actor.name(),
                today(), Instant.now(clock)));
        audit.changed(actor, "RULE_DRAFT_CREATED", ENTITY, label(draft), null);
        return RuleDto.from(draft);
    }

    @Transactional
    public RuleDto propose(Actor actor, String ruleCode, ProposeRuleChangeRequest request) {
        List<RuleVersion> versions = versions(ruleCode);
        if (versions.stream().anyMatch(v -> v.getStatus() == RuleStatus.PENDING_APPROVAL
                || v.getStatus() == RuleStatus.DRAFT)) {
            throw new ApiException(ErrorCode.CONFLICT, "A draft or pending change already exists for this rule");
        }
        RuleVersion active = active(versions);
        RuleChangeValidator.problem(JSON.readTree(active.getParameters()), request.parameters())
                .ifPresent(problem -> {
                    throw new ApiException(ErrorCode.VALIDATION_FAILED, problem);
                });
        RuleVersion proposed = rules.save(new RuleVersion(active, versions.getFirst().getRuleVersion() + 1,
                JSON.writeValueAsString(request.parameters()), request.reason().trim(), actor.userId(), actor.name(),
                today(), Instant.now(clock), Boolean.TRUE.equals(request.saveAsDraft())));
        audit.changed(actor, Boolean.TRUE.equals(request.saveAsDraft()) ? "RULE_DRAFT_CREATED" : "RULE_CHANGE_PROPOSED",
                ENTITY, label(proposed), null);
        return RuleDto.from(proposed);
    }

    @Transactional
    public RuleDto submit(Actor actor, String ruleCode) {
        List<RuleVersion> versions = versions(ruleCode);
        RuleVersion draft = versions.stream().filter(v -> v.getStatus() == RuleStatus.DRAFT).findFirst()
                .orElseThrow(() -> new ApiException(ErrorCode.CONFLICT, "This rule has no draft to submit"));
        if (versions.stream().anyMatch(v -> v.getStatus() == RuleStatus.PENDING_APPROVAL)) {
            throw new ApiException(ErrorCode.CONFLICT, "A change is already waiting for approval");
        }
        draft.submit();
        audit.changed(actor, "RULE_CHANGE_PROPOSED", ENTITY, label(draft), null);
        return RuleDto.from(draft);
    }

    @Transactional
    public RuleDto activate(Actor actor, String ruleCode) {
        List<RuleVersion> versions = versions(ruleCode);
        RuleVersion pending = versions.stream().filter(v -> v.getStatus() == RuleStatus.PENDING_APPROVAL).findFirst()
                .orElseThrow(() -> new ApiException(ErrorCode.CONFLICT, "This rule has no version awaiting approval"));
        return decideLocked(actor, versions, pending, true);
    }

    @Transactional
    public RuleDto decide(Actor actor, String ruleCode, int version, boolean approve) {
        List<RuleVersion> versions = versions(ruleCode);
        RuleVersion proposed = versions.stream().filter(v -> v.getRuleVersion() == version).findFirst()
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        return decideLocked(actor, versions, proposed, approve);
    }

    private RuleDto decideLocked(Actor actor, List<RuleVersion> versions, RuleVersion proposed, boolean approve) {
        if (proposed.getStatus() != RuleStatus.PENDING_APPROVAL) {
            throw new ApiException(ErrorCode.CONFLICT, "This version is not waiting for approval");
        }
        if (approve && proposed.getCreatedBy().equals(actor.userId())) {
            audit.denied(actor, DECISION, ENTITY, label(proposed));
            throw new ApiException(ErrorCode.FORBIDDEN, "Someone other than the person who proposed it must approve");
        }
        if (approve) {
            versions.stream().filter(v -> v.getStatus() == RuleStatus.ACTIVE).findFirst()
                    .ifPresent(v -> v.retire(today().minusDays(1)));
            proposed.activate(actor.userId(), actor.name(), today());
            audit.changed(actor, DECISION, ENTITY, label(proposed), null);
        } else {
            proposed.reject(actor.userId(), actor.name());
            audit.changed(actor, "RULE_CHANGE_REJECTED", ENTITY, label(proposed), null);
        }
        return RuleDto.from(proposed);
    }

    /** Newest first. Locked, so two people deciding at once can't both succeed. */
    private List<RuleVersion> versions(String ruleCode) {
        List<RuleVersion> versions = rules.findAndLockByRuleCode(ruleCode);
        if (versions.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND);
        }
        return versions;
    }

    private static RuleVersion active(List<RuleVersion> versions) {
        return versions.stream().filter(v -> v.getStatus() == RuleStatus.ACTIVE).findFirst()
                .orElseThrow(() -> new ApiException(ErrorCode.CONFLICT, "This rule has no active version"));
    }

    private static String label(RuleVersion v) {
        return v.getRule().getRuleCode() + "-v" + v.getRuleVersion();
    }

    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
    }
}
