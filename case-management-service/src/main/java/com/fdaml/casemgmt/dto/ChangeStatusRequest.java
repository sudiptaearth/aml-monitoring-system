package com.fdaml.casemgmt.dto;

import com.fdaml.casemgmt.entity.CaseStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code version} is the case version the user was looking at; a stale one is refused with 409. */
public record ChangeStatusRequest(
        @NotNull CaseStatus toStatus,
        @Size(max = 60) String reasonCode,
        @Size(max = 2000) String rationale,
        @NotNull Long version) {
}
