package com.fdaml.audit.controller;

import com.fdaml.audit.dto.AuditEventDto;
import com.fdaml.audit.dto.AuditSearchCriteria;
import com.fdaml.audit.dto.IntegrityResult;
import com.fdaml.audit.dto.PageResponse;
import com.fdaml.audit.security.AuditAccess;
import com.fdaml.audit.service.AuditIntegrityService;
import com.fdaml.audit.service.AuditQueryService;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only audit API (§13 GET /api/v1/audit-events). There is intentionally no PUT, PATCH or DELETE.
 */
@RestController
@RequestMapping("/api/v1/audit-events")
public class AuditEventController {

    private final AuditQueryService queries;
    private final AuditIntegrityService integrity;

    public AuditEventController(AuditQueryService queries, AuditIntegrityService integrity) {
        this.queries = queries;
        this.integrity = integrity;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('AUDITOR','COMPLIANCE_MANAGER','COMPLIANCE_ADMIN','AML_ANALYST','SENIOR_INVESTIGATOR')")
    public PageResponse<AuditEventDto> search(
            @RequestParam(required = false) String actorId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String entityId,
            @RequestParam(required = false) String correlationId,
            @RequestParam(required = false) String outcome,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate timestampFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate timestampTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort,
            Authentication auth) {
        String restrictTo = AuditAccess.hasFullAccess(auth) ? null : AuditAccess.userId(auth);
        AuditSearchCriteria criteria = new AuditSearchCriteria(actorId, action, entityId, correlationId, outcome,
                timestampFrom, timestampTo);
        return queries.search(criteria, restrictTo, page, size, sort);
    }

    /** Recomputes the hash chain and records the check. Auditors and admins only. */
    @PostMapping("/integrity-checks")
    @PreAuthorize("hasAnyRole('AUDITOR','COMPLIANCE_ADMIN')")
    public IntegrityResult verifyIntegrity(Authentication auth) {
        return IntegrityResult.from(integrity.verify(AuditAccess.userId(auth)));
    }
}
