package com.fdaml.alert.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code version} is the alert version the user was looking at; a stale one is refused with 409. */
public record AssignAlertRequest(@NotBlank @Size(max = 80) String assigneeId, @NotNull Long version) {
}
