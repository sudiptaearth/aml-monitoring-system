package com.fdaml.reporting.dto;

import com.fdaml.reporting.entity.ReportType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public final class ReportRequests {
    private ReportRequests() {
    }

    public record Create(@NotNull ReportType type, @Size(max = 40) String caseId,
                         @NotBlank @Size(max = 200) String title,
                         @NotBlank @Size(max = 4000) String narrative) {
    }

    public record Edit(@NotNull @PositiveOrZero Long version, @NotBlank @Size(max = 200) String title,
                       @NotBlank @Size(max = 4000) String narrative) {
    }

    public record Transition(@NotNull @PositiveOrZero Long version, @Size(max = 2000) String reason) {
    }

    public record Reference(@NotNull @PositiveOrZero Long version, @NotBlank @Size(max = 120) String reference) {
    }
}
