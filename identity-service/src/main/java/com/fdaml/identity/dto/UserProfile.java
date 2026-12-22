package com.fdaml.identity.dto;

import com.fdaml.identity.entity.UserAccount;
import java.util.List;

/** The signed-in user's profile as the portal needs it (GET /api/v1/auth/me). */
public record UserProfile(
        String userId,
        String username,
        String displayName,
        String team,
        List<String> roles,
        boolean mfaEnabled) {

    public static UserProfile from(UserAccount user) {
        return new UserProfile(user.getUserId(), user.getUsername(), user.getDisplayName(), user.getTeam(),
                user.roleCodes(), user.isMfaEnabled());
    }
}
