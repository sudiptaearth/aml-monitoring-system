package com.fdaml.customerrisk.dto;

import com.fdaml.customerrisk.entity.RiskAssessment;
import com.fdaml.customerrisk.rules.RiskBand;
import java.time.Instant;

public record AssessmentHistoryDto(String assessmentId, Instant assessedAt, String assessedBy, int riskScore,
                                   RiskBand riskBand, String methodologyVersion, String rationale) {

    public static AssessmentHistoryDto from(RiskAssessment a) {
        return new AssessmentHistoryDto(a.getAssessmentId(), a.getAssessedAt(), a.getAssessedBy(), a.getRiskScore(),
                a.getRiskBand(), a.getMethodologyVersion(), a.getRationale());
    }
}
