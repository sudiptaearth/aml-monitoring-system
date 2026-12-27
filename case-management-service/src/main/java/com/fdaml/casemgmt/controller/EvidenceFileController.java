package com.fdaml.casemgmt.controller;

import com.fdaml.casemgmt.security.Actor;
import com.fdaml.casemgmt.service.EvidenceFileService;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/cases/{caseId}/evidence-files")
@PreAuthorize("hasAnyRole('AML_ANALYST','SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER')")
public class EvidenceFileController {
    private final EvidenceFileService service;

    public EvidenceFileController(EvidenceFileService service) {
        this.service = service;
    }

    @GetMapping
    public List<EvidenceFileService.Document> list(@PathVariable String caseId, @AuthenticationPrincipal Jwt jwt) {
        return service.list(Actor.from(jwt), caseId);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public EvidenceFileService.Document upload(@PathVariable String caseId, @RequestParam long caseVersion,
                                                @RequestPart MultipartFile file, @AuthenticationPrincipal Jwt jwt) {
        return service.upload(Actor.from(jwt), caseId, null, caseVersion, file);
    }

    @PostMapping(value = "/{documentId}/versions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public EvidenceFileService.Document uploadVersion(@PathVariable String caseId, @PathVariable long documentId,
                                                       @RequestParam long caseVersion, @RequestPart MultipartFile file,
                                                       @AuthenticationPrincipal Jwt jwt) {
        return service.upload(Actor.from(jwt), caseId, documentId, caseVersion, file);
    }

    @GetMapping("/{documentId}/versions/{version}")
    public ResponseEntity<byte[]> download(@PathVariable String caseId, @PathVariable long documentId,
                                           @PathVariable int version, @AuthenticationPrincipal Jwt jwt) {
        EvidenceFileService.Download file = service.download(Actor.from(jwt), caseId, documentId, version);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.fileName(), java.nio.charset.StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff").body(file.bytes());
    }
}
