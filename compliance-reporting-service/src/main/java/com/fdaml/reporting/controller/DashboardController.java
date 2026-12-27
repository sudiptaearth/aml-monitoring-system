package com.fdaml.reporting.controller;

import com.fdaml.reporting.service.DashboardService;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {
    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('COMPLIANCE_ADMIN','AML_ANALYST','SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER',"
            + "'FRAUD_ANALYST','AUDITOR','READ_ONLY_MANAGEMENT')")
    public ResponseEntity<Map<String, Object>> summary(JwtAuthenticationToken authentication) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.summary(authentication));
    }
}
