package com.fdaml.casemgmt.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record CreateTaskRequest(@NotBlank @Size(max = 200) String title, @NotNull Instant dueAt,
                                @NotNull Long version) {
}
