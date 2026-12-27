package com.fdaml.customerrisk.repository;

import com.fdaml.customerrisk.entity.RiskReview;
import org.springframework.data.repository.Repository;

public interface RiskReviewRepository extends Repository<RiskReview, Long> {
    RiskReview save(RiskReview review);
}
