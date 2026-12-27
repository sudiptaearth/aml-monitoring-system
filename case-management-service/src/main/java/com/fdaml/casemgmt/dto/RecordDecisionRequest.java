package com.fdaml.casemgmt.dto;

import com.fdaml.casemgmt.entity.DecisionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RecordDecisionRequest(@NotNull DecisionType decision, @NotBlank @Size(max = 2000) String rationale,
                                    @NotNull Long version) {
}
