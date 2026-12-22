package com.fdaml.identity.dto;

import java.time.Instant;

/** Login and refresh response. The refresh token itself only ever travels in the HttpOnly cookie. */
public record TokenResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        Instant expiresAt,
        UserProfile user) {
}
