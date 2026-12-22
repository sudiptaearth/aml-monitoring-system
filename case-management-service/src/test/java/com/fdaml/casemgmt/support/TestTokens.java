package com.fdaml.casemgmt.support;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/** Mints tokens the way identity-service does, with the dev secret from application.yml. */
public final class TestTokens {

    private static final String SECRET = "dev-only-fdaml-jwt-secret-change-me-0123456789";

    private TestTokens() {
    }

    public static String bearer(String userId, String... roles) {
        return "Bearer " + token(userId, "fdaml-api", roles);
    }

    public static String token(String userId, String audience, String... roles) {
        var encoder = new NimbusJwtEncoder(new ImmutableSecret<>(
                new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("fdaml-identity").audience(List.of(audience))
                .subject(userId).issuedAt(now).expiresAt(now.plusSeconds(600)).claim("name", "Name of " + userId)
                .claim("roles", List.of(roles)).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
