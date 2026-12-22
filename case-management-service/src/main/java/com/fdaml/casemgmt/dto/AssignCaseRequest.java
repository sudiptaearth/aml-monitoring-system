package com.fdaml.casemgmt.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code version} is the case version the user was looking at; a stale one is refused with 409. */
public record AssignCaseRequest(@NotBlank @Size(max = 40) String assigneeId, @NotNull Long version) {
}
