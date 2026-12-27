package com.fdaml.customerrisk.controller;

import com.fdaml.common.audit.Actor;
import com.fdaml.customerrisk.dto.CustomerSearchCriteria;
import com.fdaml.customerrisk.dto.CustomerSummaryDto;
import com.fdaml.customerrisk.dto.PageResponse;
import com.fdaml.customerrisk.dto.RecordRiskAssessmentRequest;
import com.fdaml.customerrisk.dto.RiskProfileDto;
import com.fdaml.customerrisk.dto.RiskReviewDto;
import com.fdaml.customerrisk.dto.StartRiskReviewRequest;
import com.fdaml.customerrisk.entity.CustomerType;
import com.fdaml.customerrisk.entity.DueDiligenceStatus;
import com.fdaml.customerrisk.rules.ReviewStatus;
import com.fdaml.customerrisk.rules.FactorLevel;
import com.fdaml.customerrisk.rules.RiskBand;
import com.fdaml.customerrisk.rules.RiskDimension;
import com.fdaml.customerrisk.service.CustomerRiskQueryService;
import com.fdaml.customerrisk.service.CustomerRiskWorkService;
import jakarta.validation.Valid;
import java.util.Arrays;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Customer risk API (§13): search profiles, start reviews and record assessments. */
@RestController
@RequestMapping("/api/v1/customers")
@PreAuthorize("hasAnyRole('AML_ANALYST','FRAUD_ANALYST','SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER')")
public class CustomerRiskController {

    private final CustomerRiskQueryService queries;
    private final CustomerRiskWorkService work;

    public CustomerRiskController(CustomerRiskQueryService queries, CustomerRiskWorkService work) {
        this.queries = queries;
        this.work = work;
    }

    @GetMapping
    public PageResponse<CustomerSummaryDto> search(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) RiskBand riskBand,
            @RequestParam(required = false) ReviewStatus reviewStatus,
            @RequestParam(required = false) CustomerType customerType,
            @RequestParam(required = false) DueDiligenceStatus dueDiligenceStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort) {
        return queries.search(new CustomerSearchCriteria(search, riskBand, reviewStatus, customerType,
                dueDiligenceStatus), page, size, sort);
    }

    @GetMapping("/{customerId}/risk-profile")
    public RiskProfileDto riskProfile(@PathVariable String customerId) {
        return queries.riskProfile(customerId);
    }

    @GetMapping("/risk-factors")
    public List<FactorOption> riskFactors() {
        return Arrays.stream(FactorLevel.values())
                .map(level -> new FactorOption(level.name(), level.dimension(), level.explanation(), level.rating()))
                .toList();
    }

    public record FactorOption(String code, RiskDimension dimension, String explanation, int rating) {
    }

    @PostMapping("/{customerId}/risk-reviews")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('AML_ANALYST','SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER')")
    public RiskReviewDto startReview(@PathVariable String customerId, @Valid @RequestBody StartRiskReviewRequest request,
                                     @AuthenticationPrincipal Jwt jwt) {
        return work.startReview(Actor.of(jwt.getSubject(), jwt.getClaims()), customerId, request);
    }

    @PostMapping("/{customerId}/risk-assessments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('AML_ANALYST','SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER')")
    public RiskProfileDto recordAssessment(@PathVariable String customerId,
                                           @Valid @RequestBody RecordRiskAssessmentRequest request,
                                           @AuthenticationPrincipal Jwt jwt) {
        return work.recordAssessment(Actor.of(jwt.getSubject(), jwt.getClaims()), customerId, request);
    }
}
