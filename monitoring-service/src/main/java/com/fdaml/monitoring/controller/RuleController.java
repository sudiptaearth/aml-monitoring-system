package com.fdaml.monitoring.controller;

import com.fdaml.common.audit.Actor;
import com.fdaml.monitoring.dto.PageResponse;
import com.fdaml.monitoring.dto.CreateRuleRequest;
import com.fdaml.monitoring.dto.ProposeRuleChangeRequest;
import com.fdaml.monitoring.dto.RuleDecisionRequest;
import com.fdaml.monitoring.dto.RuleDto;
import com.fdaml.monitoring.dto.RuleSimulationDto;
import com.fdaml.monitoring.dto.RuleSimulationRequest;
import com.fdaml.monitoring.repository.RuleVersionRepository;
import com.fdaml.monitoring.service.RuleChangeService;
import com.fdaml.monitoring.service.RuleSimulationService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Lists every rule version (§13 {@code GET /api/v1/rules}) and changes thresholds with a second person's approval. */
@RestController
@RequestMapping("/api/v1/rules")
public class RuleController {

    private static final String GOVERNORS = "hasAnyRole('COMPLIANCE_ADMIN','COMPLIANCE_MANAGER')";

    private final RuleVersionRepository rules;
    private final RuleChangeService changes;
    private final RuleSimulationService simulations;

    public RuleController(RuleVersionRepository rules, RuleChangeService changes, RuleSimulationService simulations) {
        this.rules = rules;
        this.changes = changes;
        this.simulations = simulations;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(GOVERNORS)
    public RuleDto create(@Valid @RequestBody CreateRuleRequest request, @AuthenticationPrincipal Jwt jwt) {
        return changes.create(Actor.of(jwt.getSubject(), jwt.getClaims()), request);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('COMPLIANCE_ADMIN','COMPLIANCE_MANAGER','SENIOR_INVESTIGATOR','FRAUD_ANALYST','AML_ANALYST')")
    public PageResponse<RuleDto> list() {
        List<RuleDto> all = rules.findAllWithRule().stream().map(RuleDto::from).toList();
        return new PageResponse<>(all, all.size(), 1, 0, Math.max(all.size(), 1));
    }

    @PostMapping("/{ruleCode}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(GOVERNORS)
    public RuleDto propose(@PathVariable String ruleCode, @Valid @RequestBody ProposeRuleChangeRequest request,
                           @AuthenticationPrincipal Jwt jwt) {
        return changes.propose(Actor.of(jwt.getSubject(), jwt.getClaims()), ruleCode, request);
    }

    @PostMapping("/{ruleCode}/versions/{version}/decision")
    @PreAuthorize(GOVERNORS)
    public RuleDto decide(@PathVariable String ruleCode, @PathVariable int version,
                          @Valid @RequestBody RuleDecisionRequest request, @AuthenticationPrincipal Jwt jwt) {
        return changes.decide(Actor.of(jwt.getSubject(), jwt.getClaims()), ruleCode, version, request.approve());
    }

    @PostMapping("/{ruleCode}/submit-review")
    @PreAuthorize(GOVERNORS)
    public RuleDto submit(@PathVariable String ruleCode, @AuthenticationPrincipal Jwt jwt) {
        return changes.submit(Actor.of(jwt.getSubject(), jwt.getClaims()), ruleCode);
    }

    @PostMapping("/{ruleCode}/activate")
    @PreAuthorize(GOVERNORS)
    public RuleDto activate(@PathVariable String ruleCode, @AuthenticationPrincipal Jwt jwt) {
        return changes.activate(Actor.of(jwt.getSubject(), jwt.getClaims()), ruleCode);
    }

    @PostMapping("/{ruleCode}/simulate")
    @PreAuthorize(GOVERNORS)
    public RuleSimulationDto simulate(@PathVariable String ruleCode, @Valid @RequestBody RuleSimulationRequest request) {
        return simulations.simulate(ruleCode, request);
    }
}
