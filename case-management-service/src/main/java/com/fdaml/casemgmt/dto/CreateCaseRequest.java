package com.fdaml.casemgmt.dto;

import com.fdaml.casemgmt.entity.CasePriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** {@code alertId} is stored as given: this service does not look the alert up in alert-service. */
public record CreateCaseRequest(
        @NotBlank @Size(max = 200) String title,
        @NotNull CasePriority priority,
        @Pattern(regexp = "[A-Za-z0-9-]{1,40}") String customerId,
        @Pattern(regexp = "[A-Za-z0-9-]{1,40}") String alertId) {
}
