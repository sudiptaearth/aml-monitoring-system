package com.fdaml.customerrisk.dto;

import com.fdaml.customerrisk.entity.RiskReview;
import java.time.Instant;

public record RiskReviewDto(String reviewId, String customerId, String reason, String startedBy, Instant startedAt) {
    public static RiskReviewDto from(RiskReview review) {
        return new RiskReviewDto(review.getReviewId(), review.getCustomerId(), review.getReason(),
                review.getStartedBy(), review.getStartedAt());
    }
}
