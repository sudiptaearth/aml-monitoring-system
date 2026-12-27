package com.fdaml.alert.controller;

import com.fdaml.alert.config.AlertProperties.Assignee;
import com.fdaml.alert.dto.AlertDetailsDto;
import com.fdaml.alert.dto.AlertAnalytics;
import com.fdaml.alert.dto.AlertDto;
import com.fdaml.alert.dto.AlertSearchCriteria;
import com.fdaml.alert.dto.AlertSummary;
import com.fdaml.alert.dto.AssignAlertRequest;
import com.fdaml.alert.dto.DispositionRequest;
import com.fdaml.alert.dto.PageResponse;
import com.fdaml.alert.service.AlertQueryService;
import com.fdaml.alert.service.AlertWorkService;
import com.fdaml.common.audit.Actor;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Alert Queue and Alert Details (§13). Roles are checked here, per-alert permissions in {@link AlertWorkService}. */
@RestController
@RequestMapping("/api/v1/alerts")
@PreAuthorize("hasAnyRole('AML_ANALYST','FRAUD_ANALYST','SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER','AUDITOR')")
public class AlertController {

    private static final String WORKERS =
            "hasAnyRole('AML_ANALYST','FRAUD_ANALYST','SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER')";

    private final AlertQueryService queries;
    private final AlertWorkService work;

    public AlertController(AlertQueryService queries, AlertWorkService work) {
        this.queries = queries;
        this.work = work;
    }

    @GetMapping
    public PageResponse<AlertDto> search(
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String ruleCode,
            @RequestParam(required = false) String customerId,
            @RequestParam(required = false) String assignee,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort,
            @AuthenticationPrincipal Jwt jwt) {
        return queries.search(actor(jwt), new AlertSearchCriteria(severity, status, ruleCode, customerId, assignee, createdFrom,
                createdTo), page, size, sort);
    }

    @GetMapping("/{alertId}")
    public AlertDetailsDto get(@PathVariable String alertId, @AuthenticationPrincipal Jwt jwt) {
        return queries.get(actor(jwt), alertId);
    }

    /** Counts only, for the Overview of every role. */
    @GetMapping("/summary")
    @PreAuthorize("isAuthenticated()")
    public AlertSummary summary() {
        return queries.summary();
    }

    @GetMapping("/analytics")
    @PreAuthorize("hasAnyRole('SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER','AUDITOR',"
            + "'READ_ONLY_MANAGEMENT','COMPLIANCE_ADMIN')")
    public AlertAnalytics analytics() {
        return queries.analytics();
    }

    @GetMapping("/assignees")
    @PreAuthorize(WORKERS)
    public List<Assignee> assignees() {
        return work.assignees();
    }

    @PostMapping("/{alertId}/assignments")
    @PreAuthorize(WORKERS)
    public AlertDetailsDto assign(@PathVariable String alertId, @Valid @RequestBody AssignAlertRequest request,
                                  @AuthenticationPrincipal Jwt jwt) {
        work.assign(actor(jwt), alertId, request);
        return queries.get(actor(jwt), alertId);
    }

    @PostMapping("/{alertId}/dispositions")
    @PreAuthorize(WORKERS)
    public AlertDetailsDto close(@PathVariable String alertId, @Valid @RequestBody DispositionRequest request,
                                 @AuthenticationPrincipal Jwt jwt) {
        work.close(actor(jwt), alertId, request);
        return queries.get(actor(jwt), alertId);
    }

    private static Actor actor(Jwt jwt) {
        return Actor.of(jwt.getSubject(), jwt.getClaims());
    }
}
