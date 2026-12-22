package com.fdaml.identity.dto;

import com.fdaml.identity.entity.UserAccount;
import java.time.Instant;
import java.util.List;

/** One row of the Users & Roles screen (§12 page 18). No password hash, no tokens. */
public record AdminUserView(
        String userId,
        String username,
        String displayName,
        String team,
        List<String> roles,
        String status,
        boolean mfaEnabled,
        int failedLoginCount,
        Instant lastLoginAt) {

    public static AdminUserView from(UserAccount u) {
        return new AdminUserView(u.getUserId(), u.getUsername(), u.getDisplayName(), u.getTeam(), u.roleCodes(),
                u.getStatus().name(), u.isMfaEnabled(), u.getFailedLoginCount(), u.getLastLoginAt());
    }
}
