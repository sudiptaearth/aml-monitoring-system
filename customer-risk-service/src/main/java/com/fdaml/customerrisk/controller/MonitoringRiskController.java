package com.fdaml.customerrisk.controller;

import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.customerrisk.service.CustomerRiskQueryService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Minimal risk snapshot for the monitoring service, authenticated with a dedicated credential. */
@RestController
@RequestMapping("/api/v1/internal/monitoring/customer-risk")
public class MonitoringRiskController {
    private final CustomerRiskQueryService queries;
    private final String key;

    public MonitoringRiskController(CustomerRiskQueryService queries,
                                    @Value("${fdaml.monitoring-risk.key:}") String key) {
        this.queries = queries;
        this.key = key;
    }

    @GetMapping("/{customerId}")
    public Snapshot snapshot(@PathVariable String customerId,
                             @RequestHeader(value = "X-Monitoring-Risk-Key", required = false) String supplied) {
        if (key.length() < 32) {
            throw new ApiException(ErrorCode.DEPENDENCY_UNAVAILABLE);
        }
        if (supplied == null || !MessageDigest.isEqual(key.getBytes(StandardCharsets.UTF_8),
                supplied.getBytes(StandardCharsets.UTF_8))) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        var profile = queries.riskProfile(customerId);
        return new Snapshot(profile.customerId(), profile.riskScore(), profile.riskBand().name(),
                profile.methodologyVersion(), profile.assessedAt());
    }

    public record Snapshot(String customerId, int riskScore, String riskBand, String methodologyVersion,
                           Instant assessedAt) {
    }
}
