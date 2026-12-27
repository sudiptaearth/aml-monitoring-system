package com.fdaml.customerrisk.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StartRiskReviewRequest(@NotBlank @Size(max = 500) String reason) {
}
