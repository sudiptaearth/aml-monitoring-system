package com.fdaml.monitoring.controller;

import com.fdaml.monitoring.dto.MonitoringSummary;
import com.fdaml.monitoring.entity.MonitoringResult;
import com.fdaml.monitoring.repository.MonitoringResultRepository;
import com.fdaml.monitoring.repository.RuleMatchRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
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
}
