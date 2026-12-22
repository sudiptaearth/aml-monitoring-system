package com.fdaml.identity.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record UpdateRolesRequest(
        @NotNull @Size(min = 1, max = 7) List<String> roles,
        @NotNull AdminChangeReason reasonCode) {
}
