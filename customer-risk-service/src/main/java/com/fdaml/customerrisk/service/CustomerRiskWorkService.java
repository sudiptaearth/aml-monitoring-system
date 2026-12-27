package com.fdaml.customerrisk.service;

import com.fdaml.common.audit.Actor;
import com.fdaml.common.audit.AuditTrail;
import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.customerrisk.dto.RecordRiskAssessmentRequest;
import com.fdaml.customerrisk.dto.RiskProfileDto;
import com.fdaml.customerrisk.dto.RiskReviewDto;
import com.fdaml.customerrisk.dto.StartRiskReviewRequest;
import com.fdaml.customerrisk.entity.CustomerProfile;
import com.fdaml.customerrisk.entity.RiskAssessment;
import com.fdaml.customerrisk.entity.RiskReview;
import com.fdaml.customerrisk.repository.CustomerProfileRepository;
import com.fdaml.customerrisk.repository.RiskAssessmentRepository;
import com.fdaml.customerrisk.repository.RiskReviewRepository;
import com.fdaml.customerrisk.rules.FactorLevel;
import com.fdaml.customerrisk.rules.RiskMethodology;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerRiskWorkService {

    private final CustomerProfileRepository customers;
    private final RiskAssessmentRepository assessments;
    private final RiskReviewRepository reviews;
    private final AuditTrail audit;
    private final Clock clock;

    public CustomerRiskWorkService(CustomerProfileRepository customers, RiskAssessmentRepository assessments,
                                   RiskReviewRepository reviews, AuditTrail audit, Clock clock) {
        this.customers = customers;
        this.assessments = assessments;
        this.reviews = reviews;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public RiskReviewDto startReview(Actor actor, String customerId, StartRiskReviewRequest request) {
        CustomerProfile customer = customer(customerId);
        RiskReview review = reviews.save(new RiskReview("RR-" + UUID.randomUUID(), customer, request.reason().trim(),
                actor.userId(), clock.instant().truncatedTo(ChronoUnit.MICROS)));
        audit.changed(actor, "RISK_REVIEW_STARTED", "CUSTOMER", customerId, null);
        return RiskReviewDto.from(review);
    }

    @Transactional
    public RiskProfileDto recordAssessment(Actor actor, String customerId, RecordRiskAssessmentRequest request) {
        CustomerProfile customer = customer(customerId);
        if (request.factors().stream().map(FactorLevel::dimension).distinct().count() != request.factors().size()) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "Only one factor per risk dimension is allowed");
        }
        RiskAssessment assessment = new RiskAssessment("RA-" + UUID.randomUUID(), customer,
                RiskMethodology.V1_0.score(request.factors()), request.rationale().trim(), actor.userId(),
                clock.instant().truncatedTo(ChronoUnit.MICROS));
        assessments.save(assessment);
        customers.flush();
        audit.changed(actor, "RISK_ASSESSMENT_RECORDED", "CUSTOMER", customerId, null);
        return RiskProfileDto.from(customer, assessments.findByCustomerOrderByAssessedAtDescIdDesc(customer));
    }

    private CustomerProfile customer(String customerId) {
        return customers.findByCustomerId(customerId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
    }
}
