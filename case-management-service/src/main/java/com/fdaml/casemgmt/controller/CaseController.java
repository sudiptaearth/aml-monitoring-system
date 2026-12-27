package com.fdaml.casemgmt.controller;

import com.fdaml.casemgmt.config.CaseProperties.Assignee;
import com.fdaml.casemgmt.dto.AddNoteRequest;
import com.fdaml.casemgmt.dto.AddEvidenceRequest;
import com.fdaml.casemgmt.dto.AssignCaseRequest;
import com.fdaml.casemgmt.dto.CaseCounts;
import com.fdaml.casemgmt.dto.CaseAnalytics;
import com.fdaml.casemgmt.dto.CaseDetail;
import com.fdaml.casemgmt.dto.CaseSearchCriteria;
import com.fdaml.casemgmt.dto.CaseSummary;
import com.fdaml.casemgmt.dto.ChangeStatusRequest;
import com.fdaml.casemgmt.dto.CreateCaseRequest;
import com.fdaml.casemgmt.dto.CreateTaskRequest;
import com.fdaml.casemgmt.dto.CompleteTaskRequest;
import com.fdaml.casemgmt.dto.PageResponse;
import com.fdaml.casemgmt.dto.RecordDecisionRequest;
import com.fdaml.casemgmt.entity.CasePriority;
import com.fdaml.casemgmt.entity.CaseStatus;
import com.fdaml.casemgmt.security.Actor;
import com.fdaml.casemgmt.service.CaseService;
import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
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
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Case API (§13). Roles are checked here, per-case permissions in {@link CaseService}. */
@RestController
@RequestMapping("/api/v1/cases")
@PreAuthorize("hasAnyRole('AML_ANALYST','SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER')")
public class CaseController {

    private static final int MAX_KEY_LENGTH = 80;

    private final CaseService service;

    public CaseController(CaseService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<CaseSummary> search(
            @RequestParam(required = false) CaseStatus status,
            @RequestParam(required = false) Boolean open,
            @RequestParam(required = false) CasePriority priority,
            @RequestParam(required = false) String owner,
            @RequestParam(required = false) String alertId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort,
            @AuthenticationPrincipal Jwt jwt) {
        return service.search(Actor.from(jwt), new CaseSearchCriteria(status, open, priority, owner, alertId), page,
                size, sort);
    }

    /** Counts only, for the Overview. Fraud analysts have no access to cases, so not for them. */
    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('AML_ANALYST','SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER','AUDITOR',"
            + "'READ_ONLY_MANAGEMENT','COMPLIANCE_ADMIN')")
    public CaseCounts summary(@AuthenticationPrincipal Jwt jwt) {
        return service.counts(Actor.from(jwt));
    }

    @GetMapping("/analytics")
    @PreAuthorize("hasAnyRole('SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER','AUDITOR',"
            + "'READ_ONLY_MANAGEMENT','COMPLIANCE_ADMIN')")
    public CaseAnalytics analytics() {
        return service.analytics();
    }

    @GetMapping("/assignees")
    public List<Assignee> assignees() {
        return service.assignees();
    }

    @GetMapping("/{caseId}")
    public CaseDetail get(@PathVariable String caseId, @AuthenticationPrincipal Jwt jwt) {
        return service.get(Actor.from(jwt), caseId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CaseDetail create(@Valid @RequestBody CreateCaseRequest request,
                             @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
                             @AuthenticationPrincipal Jwt jwt) {
        if (idempotencyKey != null && (idempotencyKey.isBlank() || idempotencyKey.length() > MAX_KEY_LENGTH)) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED);
        }
        return service.create(Actor.from(jwt), request, idempotencyKey);
    }

    @PostMapping("/{caseId}/assignments")
    public CaseDetail assign(@PathVariable String caseId, @Valid @RequestBody AssignCaseRequest request,
                             @AuthenticationPrincipal Jwt jwt) {
        return service.assign(Actor.from(jwt), caseId, request.assigneeId(), request.version());
    }

    @PostMapping("/{caseId}/status-changes")
    public CaseDetail changeStatus(@PathVariable String caseId, @Valid @RequestBody ChangeStatusRequest request,
                                   @AuthenticationPrincipal Jwt jwt) {
        return service.changeStatus(Actor.from(jwt), caseId, request);
    }

    @PostMapping("/{caseId}/notes")
    public CaseDetail addNote(@PathVariable String caseId, @Valid @RequestBody AddNoteRequest request,
                              @AuthenticationPrincipal Jwt jwt) {
        return service.addNote(Actor.from(jwt), caseId, request.body());
    }

    @PostMapping("/{caseId}/evidence")
    public CaseDetail addEvidence(@PathVariable String caseId, @Valid @RequestBody AddEvidenceRequest request,
                                  @AuthenticationPrincipal Jwt jwt) {
        return service.addEvidence(Actor.from(jwt), caseId, request);
    }

    @PostMapping("/{caseId}/tasks")
    public CaseDetail createTask(@PathVariable String caseId, @Valid @RequestBody CreateTaskRequest request,
                                 @AuthenticationPrincipal Jwt jwt) {
        return service.createTask(Actor.from(jwt), caseId, request);
    }

    @PostMapping("/{caseId}/tasks/{taskId}/complete")
    public CaseDetail completeTask(@PathVariable String caseId, @PathVariable Long taskId,
                                   @Valid @RequestBody CompleteTaskRequest request, @AuthenticationPrincipal Jwt jwt) {
        return service.completeTask(Actor.from(jwt), caseId, taskId, request.version());
    }

    @PostMapping("/{caseId}/decisions")
    public CaseDetail recordDecision(@PathVariable String caseId, @Valid @RequestBody RecordDecisionRequest request,
                                     @AuthenticationPrincipal Jwt jwt) {
        return service.recordDecision(Actor.from(jwt), caseId, request);
    }
}
