package com.fdaml.customerrisk.dto;

import com.fdaml.customerrisk.rules.FactorLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record RecordRiskAssessmentRequest(
        @NotNull @Size(max = 7) List<@NotNull FactorLevel> factors,
        @NotBlank @Size(max = 500) String rationale) {
}
