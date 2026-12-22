package com.fdaml.identity.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "fdaml")
public record IdentityProperties(Security security, Demo demo) {

    public record Security(Jwt jwt, Refresh refresh, int maxFailedLogins) {
    }

    public record Jwt(String secret, String issuer, String audience, Duration accessTokenTtl) {
    }

    public record Refresh(Duration ttl, boolean cookieSecure) {
    }

    public record Demo(boolean seedUsers, String password) {
    }
}
