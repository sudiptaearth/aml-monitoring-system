package com.fdaml.customerrisk.service;

import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.customerrisk.dto.CustomerSearchCriteria;
import com.fdaml.customerrisk.dto.CustomerSummaryDto;
import com.fdaml.customerrisk.dto.PageResponse;
import com.fdaml.customerrisk.dto.RiskProfileDto;
import com.fdaml.customerrisk.entity.CustomerProfile;
import com.fdaml.customerrisk.repository.CustomerProfileRepository;
import com.fdaml.customerrisk.repository.RiskAssessmentRepository;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerRiskQueryService {

    /** API sort names to entity fields; anything else falls back to highest risk first. */
    private static final Map<String, String> SORTABLE = Map.of("customerId", "customerId",
            "displayName", "displayName", "riskScore", "riskScore", "nextReviewDueOn", "nextReviewDueOn",
            "assessedAt", "assessedAt");
    private static final int MAX_PAGE_SIZE = 100;
    private static final char ESCAPE = '!';

    private final CustomerProfileRepository customers;
    private final RiskAssessmentRepository assessments;

    public CustomerRiskQueryService(CustomerProfileRepository customers, RiskAssessmentRepository assessments) {
        this.customers = customers;
        this.assessments = assessments;
    }

    @Transactional(readOnly = true)
    public PageResponse<CustomerSummaryDto> search(CustomerSearchCriteria c, int page, int size, String sortParam) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), sort(sortParam));
        Specification<CustomerProfile> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (c.search() != null && !c.search().isBlank()) {
                String like = "%" + escape(c.search().trim().toLowerCase(Locale.ROOT)) + "%";
                p.add(cb.or(cb.like(cb.lower(root.get("customerId")), like, ESCAPE),
                        cb.like(cb.lower(root.get("displayName")), like, ESCAPE)));
            }
            addEquals(p, cb, root.get("riskBand"), c.riskBand());
            addEquals(p, cb, root.get("reviewStatus"), c.reviewStatus());
            addEquals(p, cb, root.get("customerType"), c.customerType());
            addEquals(p, cb, root.get("dueDiligenceStatus"), c.dueDiligenceStatus());
            return cb.and(p.toArray(Predicate[]::new));
        };
        return PageResponse.of(customers.findAll(spec, pageable).map(CustomerSummaryDto::from));
    }

    @Transactional(readOnly = true)
    public RiskProfileDto riskProfile(String customerId) {
        CustomerProfile customer = customers.findByCustomerId(customerId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        return RiskProfileDto.from(customer, assessments.findByCustomerOrderByAssessedAtDescIdDesc(customer));
    }

    private static void addEquals(List<Predicate> predicates, CriteriaBuilder cb,
                                  Path<?> field, Object value) {
        if (value != null) {
            predicates.add(cb.equal(field, value));
        }
    }

    /** Treats % and _ typed by the user as plain characters. */
    private static String escape(String text) {
        return text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    private static Sort sort(String sortParam) {
        Sort.Order tieBreak = Sort.Order.asc("customerId");
        String[] parts = sortParam == null ? new String[] {""} : sortParam.split(",");
        String field = parts.length == 0 ? null : SORTABLE.get(parts[0].trim());
        if (field == null) {
            return Sort.by(Sort.Order.desc("riskScore"), tieBreak);
        }
        boolean asc = parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim());
        Sort.Order order = asc ? Sort.Order.asc(field) : Sort.Order.desc(field);
        return "customerId".equals(field) ? Sort.by(order) : Sort.by(order, tieBreak);
    }
}
