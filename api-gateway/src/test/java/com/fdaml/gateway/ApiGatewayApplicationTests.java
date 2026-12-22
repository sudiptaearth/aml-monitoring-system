package com.fdaml.gateway;

import com.fdaml.common.web.CorrelationId;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "eureka.client.enabled=false")
@AutoConfigureWebTestClient
class ApiGatewayApplicationTests {

    private static final String SECRET = "dev-only-fdaml-jwt-secret-change-me-0123456789";

    @Autowired
    private WebTestClient client;

    private static String token(String audience, Instant expiresAt, String... roles) {
        var encoder = new NimbusJwtEncoder(new ImmutableSecret<>(
                new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("fdaml-identity").audience(List.of(audience))
                .subject("USR-1").issuedAt(expiresAt.minusSeconds(900)).expiresAt(expiresAt)
                .claim("roles", List.of(roles)).build();
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private static String valid(String... roles) {
        return token("fdaml-api", Instant.now().plusSeconds(600), roles);
    }

    @Test
    void gatewayIsHealthy() {
        client.get().uri("/actuator/health").exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.status").isEqualTo("UP");
    }

    @Test
    void exposesEveryServiceRouteToAdminsOnly() {
        client.get().uri("/actuator/gateway/routes").exchange().expectStatus().isUnauthorized();
        client.get().uri("/actuator/gateway/routes").header("Authorization", valid("AML_ANALYST")).exchange()
                .expectStatus().isForbidden();
        client.get().uri("/actuator/gateway/routes").header("Authorization", valid("COMPLIANCE_ADMIN")).exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.length()").isEqualTo(8);
    }

    @Test
    void apiWithoutTokenIs401InErrorShapeWithCorrelationId() {
        client.get().uri("/api/v1/alerts").header(CorrelationId.HEADER, "corr-gw-0").exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().valueEquals(CorrelationId.HEADER, "corr-gw-0")
                .expectBody().jsonPath("$.code").isEqualTo("UNAUTHENTICATED")
                .jsonPath("$.correlationId").isEqualTo("corr-gw-0");
    }

    @Test
    void expiredOrWrongAudienceTokensAreRejected() {
        client.get().uri("/api/v1/alerts").header("Authorization", token("fdaml-api", Instant.now().minusSeconds(120)))
                .exchange().expectStatus().isUnauthorized();
        client.get().uri("/api/v1/alerts").header("Authorization", token("other", Instant.now().plusSeconds(600)))
                .exchange().expectStatus().isUnauthorized();
    }

    @Test
    void signInEndpointsAreOpen() {
        // No identity-service instance is registered here, so the route answers 503, not 401.
        client.post().uri("/api/v1/auth/login").exchange().expectStatus().isEqualTo(503);
    }

    @Test
    void routedRequestsGetACorrelationId() {
        // Valid token, but no service instances are registered in this test, so the route answers 503;
        // the correlation ID must still come back.
        client.get().uri("/api/v1/alerts").header("Authorization", valid("AML_ANALYST"))
                .header(CorrelationId.HEADER, "corr-gw-1").exchange()
                .expectHeader().valueEquals(CorrelationId.HEADER, "corr-gw-1");
    }
}
