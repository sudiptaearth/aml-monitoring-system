package com.fdaml.alert.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Closes an alert that needs no case. {@code version} is the alert version the user was looking at. */
public record DispositionRequest(@NotNull Outcome outcome, @NotBlank @Size(min = 20, max = 2000) String rationale,
                                 @NotNull Long version) {

    public enum Outcome {
        FALSE_POSITIVE, NO_CONCERN
    }
}
