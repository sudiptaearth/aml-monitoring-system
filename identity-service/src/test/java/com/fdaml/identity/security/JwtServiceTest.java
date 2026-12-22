package com.fdaml.identity.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fdaml.identity.config.IdentityProperties;
import com.fdaml.identity.entity.UserAccount;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-unit-test-secret-0123456789";

    private static IdentityProperties props(String secret, String audience, Duration ttl) {
        return new IdentityProperties(
                new IdentityProperties.Security(
                        new IdentityProperties.Jwt(secret, "fdaml-identity", audience, ttl),
                        new IdentityProperties.Refresh(Duration.ofHours(8), false), 5),
                new IdentityProperties.Demo(false, "x"));
    }

    private static UserAccount user() {
        return new UserAccount("USR-9", "u9", "User Nine", null, null, "hash", Set.of(), Instant.now());
    }

    @Test
    void tokenCarriesIssuerAudienceSubjectSessionAndExpiry() {
        JwtService service = new JwtService(props(SECRET, "fdaml-api", Duration.ofMinutes(15)), Clock.systemUTC());
        JwtService.IssuedToken issued = service.issueAccessToken(user(), "sess-1");
        Jwt jwt = service.decoder().decode(issued.value());
        assertThat(jwt.getSubject()).isEqualTo("USR-9");
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("fdaml-identity");
        assertThat(jwt.getAudience()).containsExactly("fdaml-api");
        assertThat(jwt.getClaimAsString(JwtService.SESSION_CLAIM)).isEqualTo("sess-1");
        assertThat(issued.expiresInSeconds()).isEqualTo(900);
    }

    @Test
    void expiredTokenIsRejected() {
        Clock past = Clock.fixed(Instant.now().minus(Duration.ofHours(1)), ZoneOffset.UTC);
        JwtService issuer = new JwtService(props(SECRET, "fdaml-api", Duration.ofMinutes(15)), past);
        String token = issuer.issueAccessToken(user(), "s").value();
        JwtService validator = new JwtService(props(SECRET, "fdaml-api", Duration.ofMinutes(15)), Clock.systemUTC());
        assertThatThrownBy(() -> validator.decoder().decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenForAnotherAudienceIsRejected() {
        String token = new JwtService(props(SECRET, "other-api", Duration.ofMinutes(15)), Clock.systemUTC())
                .issueAccessToken(user(), "s").value();
        JwtService validator = new JwtService(props(SECRET, "fdaml-api", Duration.ofMinutes(15)), Clock.systemUTC());
        assertThatThrownBy(() -> validator.decoder().decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void shortSecretIsRefused() {
        assertThatThrownBy(() -> new JwtService(props("short", "fdaml-api", Duration.ofMinutes(1)), Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class);
    }
}
