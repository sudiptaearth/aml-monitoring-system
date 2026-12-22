package com.fdaml.customerrisk.controller;

import com.fdaml.customerrisk.dto.CustomerSearchCriteria;
import com.fdaml.customerrisk.dto.CustomerSummaryDto;
import com.fdaml.customerrisk.dto.PageResponse;
import com.fdaml.customerrisk.dto.RiskProfileDto;
import com.fdaml.customerrisk.entity.CustomerType;
import com.fdaml.customerrisk.entity.DueDiligenceStatus;
import com.fdaml.customerrisk.rules.ReviewStatus;
import com.fdaml.customerrisk.rules.RiskBand;
import com.fdaml.customerrisk.service.CustomerRiskQueryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Customer risk API (§13): search customers and read one customer's explained risk profile. Read-only so far. */
@RestController
@RequestMapping("/api/v1/customers")
@PreAuthorize("hasAnyRole('AML_ANALYST','FRAUD_ANALYST','SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER')")
public class CustomerRiskController {

    private final CustomerRiskQueryService queries;

    public CustomerRiskController(CustomerRiskQueryService queries) {
        this.queries = queries;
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
}
