package com.fdaml.reporting.controller;

import com.fdaml.common.audit.Actor;
import com.fdaml.reporting.dto.ReportDto;
import com.fdaml.reporting.dto.ReportRequests;
import com.fdaml.reporting.service.ReportService;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import java.nio.charset.StandardCharsets;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/compliance-reports")
public class ReportController {
    private static final String READERS = "hasAnyRole('SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER','AUDITOR','READ_ONLY_MANAGEMENT')";
    private static final String PREPARERS = "hasAnyRole('SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER')";
    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(READERS)
    public PageResponse<ReportDto> list(@AuthenticationPrincipal Jwt jwt,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        Page<ReportDto> result = service.list(actor(jwt), page, size);
        return new PageResponse<>(result.getContent(), result.getTotalElements(), result.getTotalPages(),
                result.getNumber(), result.getSize());
    }

    @GetMapping("/{id}")
    @PreAuthorize(READERS)
    public ReportDto get(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        return service.get(actor(jwt), id);
    }

    @GetMapping(value = "/{id}/export", produces = "text/csv")
    @PreAuthorize("hasAnyRole('COMPLIANCE_MANAGER','AUDITOR')")
    public ResponseEntity<byte[]> export(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        byte[] content = service.exportCsv(actor(jwt), id).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(id + ".csv").build().toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(content);
    }

    @GetMapping(value = "/{id}/export/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasAnyRole('COMPLIANCE_MANAGER','AUDITOR')")
    public ResponseEntity<byte[]> exportPdf(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) throws IOException {
        byte[] content = service.exportPdf(actor(jwt), id);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(id + ".pdf").build().toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(content);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(PREPARERS)
    public ReportDto create(@AuthenticationPrincipal Jwt jwt, @RequestHeader(value = "Idempotency-Key", required = false) String key,
                            @Valid @RequestBody ReportRequests.Create request) {
        return service.create(actor(jwt), jwt.getTokenValue(), key, request);
    }

    @PutMapping("/{id}")
    @PreAuthorize(PREPARERS)
    public ReportDto edit(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
                          @Valid @RequestBody ReportRequests.Edit request) {
        return service.edit(actor(jwt), id, request);
    }

    @PostMapping("/{id}/validate")
    @PreAuthorize(PREPARERS)
    public ReportDto validate(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
                              @Valid @RequestBody ReportRequests.Transition request) {
        return transition(jwt, id, ReportService.Action.VALIDATE, request.version(), null);
    }

    @PostMapping("/{id}/submit-review")
    @PreAuthorize(PREPARERS)
    public ReportDto submitReview(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
                                  @Valid @RequestBody ReportRequests.Transition request) {
        return transition(jwt, id, ReportService.Action.SUBMIT_REVIEW, request.version(), null);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('COMPLIANCE_MANAGER')")
    public ReportDto approve(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
                             @Valid @RequestBody ReportRequests.Transition request) {
        return transition(jwt, id, ReportService.Action.APPROVE, request.version(), null);
    }

    @PostMapping("/{id}/return")
    @PreAuthorize("hasRole('COMPLIANCE_MANAGER')")
    public ReportDto returnReport(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
                                  @Valid @RequestBody ReportRequests.Transition request) {
        return transition(jwt, id, ReportService.Action.RETURN, request.version(), request.reason());
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasRole('COMPLIANCE_MANAGER')")
    public ReportDto submit(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
                            @Valid @RequestBody ReportRequests.Reference request) {
        return transition(jwt, id, ReportService.Action.SUBMIT, request.version(), request.reference());
    }

    @PostMapping("/{id}/acknowledge")
    @PreAuthorize("hasRole('COMPLIANCE_MANAGER')")
    public ReportDto acknowledge(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
                                 @Valid @RequestBody ReportRequests.Reference request) {
        return transition(jwt, id, ReportService.Action.ACKNOWLEDGE, request.version(), request.reference());
    }

    @PostMapping("/{id}/amend")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(PREPARERS)
    public ReportDto amend(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
                           @RequestHeader(value = "Idempotency-Key", required = false) String key,
                           @Valid @RequestBody ReportRequests.Transition request) {
        return service.amend(actor(jwt), jwt.getTokenValue(), id, request.version(), key);
    }

    private ReportDto transition(Jwt jwt, String id, ReportService.Action action, Long version, String value) {
        return service.transition(actor(jwt), jwt.getTokenValue(), id, action, version, value);
    }

    private static Actor actor(Jwt jwt) {
        return Actor.of(jwt.getSubject(), jwt.getClaims());
    }

    public record PageResponse<T>(List<T> content, long totalElements, int totalPages, int number, int size) {
    }
}
