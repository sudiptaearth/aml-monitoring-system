package com.fdaml.identity.security;

import com.fdaml.identity.config.IdentityProperties;
import com.fdaml.identity.entity.UserAccount;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

/**
 * Issues and validates access tokens (§16): HS256-signed JWTs with issuer, audience, subject (public user id),
 * roles and a short expiry. See docs/adr/0003-jwt-refresh-cookie.md.
 */
@Component
public class JwtService {

    public static final String ROLES_CLAIM = "roles";
    public static final String SESSION_CLAIM = "sid";

    private final IdentityProperties.Jwt config;
    private final Clock clock;
    private final JwtEncoder encoder;
    private final NimbusJwtDecoder decoder;

    public JwtService(IdentityProperties properties, Clock clock) {
        this.config = properties.security().jwt();
        this.clock = clock;
        byte[] secret = config.secret().getBytes(StandardCharsets.UTF_8);
        if (secret.length < 32) {
            throw new IllegalStateException("fdaml.security.jwt.secret must be at least 32 bytes for HS256");
        }
        SecretKey key = new SecretKeySpec(secret, "HmacSHA256");
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        this.decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        this.decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(config.issuer()), audienceValidator(config.audience())));
    }

    public IssuedToken issueAccessToken(UserAccount user, String sessionId) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(config.accessTokenTtl());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString())
                .issuer(config.issuer())
                .audience(List.of(config.audience()))
                .subject(user.getUserId())
                .issuedAt(now)
                .notBefore(now)
                .expiresAt(expiresAt)
                .claim("preferred_username", user.getUsername())
                .claim("name", user.getDisplayName())
                .claim(ROLES_CLAIM, user.roleCodes())
                .claim(SESSION_CLAIM, sessionId)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(token, expiresAt, config.accessTokenTtl().toSeconds());
    }

    public JwtDecoder decoder() {
        return decoder;
    }

    private static OAuth2TokenValidator<Jwt> audienceValidator(String audience) {
        return jwt -> jwt.getAudience() != null && jwt.getAudience().contains(audience)
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Wrong audience", null));
    }

    public record IssuedToken(String value, Instant expiresAt, long expiresInSeconds) {
    }
}
