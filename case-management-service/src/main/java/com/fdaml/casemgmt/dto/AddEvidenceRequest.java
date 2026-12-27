package com.fdaml.casemgmt.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddEvidenceRequest(
        @NotBlank @Size(max = 255) String fileName,
        @NotBlank @Size(max = 200) @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9._:-]*") String externalReference,
        @NotBlank @Pattern(regexp = "[A-Fa-f0-9]{64}") String declaredSha256,
        @NotNull Long version) {
}
