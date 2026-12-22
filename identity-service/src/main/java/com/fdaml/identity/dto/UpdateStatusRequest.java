package com.fdaml.identity.dto;

import com.fdaml.identity.entity.UserStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateStatusRequest(@NotNull UserStatus status, @NotNull AdminChangeReason reasonCode) {
}
