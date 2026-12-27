package com.fdaml.monitoring.controller;

import com.fdaml.common.dto.MonitoringResultDto;
import com.fdaml.common.dto.MonitoringResultDto.RuleMatchDto;
import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.monitoring.dto.MonitoringSummary;
import com.fdaml.monitoring.entity.MonitoringResult;
import com.fdaml.monitoring.repository.MonitoringResultRepository;
import com.fdaml.monitoring.repository.RuleMatchRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/monitoring-results")
public class MonitoringResultController {

    private final MonitoringResultRepository results;
    private final RuleMatchRepository matches;

    public MonitoringResultController(MonitoringResultRepository results, RuleMatchRepository matches) {
        this.results = results;
        this.matches = matches;
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('COMPLIANCE_ADMIN','COMPLIANCE_MANAGER','SENIOR_INVESTIGATOR','FRAUD_ANALYST','AML_ANALYST')")
    public MonitoringSummary summary() {
        return new MonitoringSummary(results.count(), results.countByOutcome(MonitoringResult.MATCHED), matches.count());
    }

    @GetMapping("/transactions/{transactionId}")
    @PreAuthorize("hasAnyRole('AML_ANALYST','FRAUD_ANALYST','SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER')")
    @Transactional(readOnly = true)
    public MonitoringResultDto forTransaction(@PathVariable String transactionId) {
        MonitoringResult result = results.findByTransactionId(transactionId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "No monitoring result is available"));
        var ruleMatches = matches.findByTransactionIdOrderById(transactionId).stream()
                .map(m -> new RuleMatchDto(m.getMatchId(), m.getRuleCode(), m.getRuleName(), m.getRuleVersion(),
                        m.getSeverity().name(), m.getReasonCode(), m.getExplanation(), m.getParameters(),
                        m.getWindowStart(), m.getWindowEnd(), m.getTransactionCount(), m.getTransactionIds(),
                        m.getMatchedAt()))
                .toList();
        return new MonitoringResultDto(result.getTransactionId(), result.getCustomerId(), result.getOutcome(),
                result.getRulesEvaluated(), result.getWarnings(), result.getEvaluatedAt(), ruleMatches);
    }
}
