package com.fdaml.gateway.security;

import com.fdaml.common.error.ErrorCode;
import com.fdaml.common.error.ErrorResponse;
import com.fdaml.common.web.CorrelationId;
import java.nio.charset.StandardCharsets;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.util.matcher.AndServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.NegatedServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

/**
 * Edge authentication (§3, §16): every /api request except sign-in, refresh and sign-out needs a valid access
 * token (signature, issuer, audience, expiry). This is a first gate only; each service still validates the token
 * and enforces its own permissions, so a request that bypasses the gateway gains nothing.
 */
@Configuration
@EnableWebFluxSecurity
public class GatewaySecurityConfig {

    private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules().build();

    @Bean
    ReactiveJwtDecoder jwtDecoder(@Value("${fdaml.security.jwt.secret}") String secret,
                                  @Value("${fdaml.security.jwt.issuer}") String issuer,
                                  @Value("${fdaml.security.jwt.audience}") String audience) {
        NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder
                .withSecretKey(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"))
                .macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer),
                jwt -> jwt.getAudience() != null && jwt.getAudience().contains(audience)
                        ? OAuth2TokenValidatorResult.success()
                        : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Wrong audience", null))));
        return decoder;
    }

    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http, ReactiveJwtDecoder decoder,
                                                  @Value("${fdaml.portal.directory:}") String portalDirectory) {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("roles");
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);

        // The portal's own files are public, like on the web server that normally serves them (see PortalConfig).
        if (!portalDirectory.isBlank()) {
            http.authorizeExchange(ex -> ex
                    .matchers(new AndServerWebExchangeMatcher(
                            ServerWebExchangeMatchers.pathMatchers(HttpMethod.GET, "/**"),
                            new NegatedServerWebExchangeMatcher(
                                    ServerWebExchangeMatchers.pathMatchers("/api/**", "/actuator/**")))).permitAll());
        }
        return http
                // Stateless bearer tokens; the refresh/logout CSRF check lives in identity-service.
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .authorizeExchange(ex -> ex
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        .pathMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .pathMatchers(HttpMethod.POST,
                                "/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout").permitAll()
                        .pathMatchers("/actuator/**").hasRole("COMPLIANCE_ADMIN")
                        .pathMatchers("/api/**").authenticated()
                        .anyExchange().denyAll())
                .oauth2ResourceServer(rs -> rs
                        .jwt(jwt -> jwt.jwtDecoder(decoder)
                                .jwtAuthenticationConverter(new ReactiveJwtAuthenticationConverterAdapter(converter)))
                        .authenticationEntryPoint((exchange, ex) -> write(exchange, ErrorCode.UNAUTHENTICATED))
                        .accessDeniedHandler((exchange, ex) -> write(exchange, ErrorCode.FORBIDDEN)))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((exchange, e) -> write(exchange, ErrorCode.UNAUTHENTICATED))
                        .accessDeniedHandler((exchange, e) -> write(exchange, ErrorCode.FORBIDDEN)))
                .build();
    }

    private static Mono<Void> write(ServerWebExchange exchange, ErrorCode code) {
        String correlationId = CorrelationId.sanitizeOrCreate(
                exchange.getRequest().getHeaders().getFirst(CorrelationId.HEADER));
        ServerHttpResponse response = exchange.getResponse();
        response.setRawStatusCode(code.status());
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        response.getHeaders().set(CorrelationId.HEADER, correlationId);
        byte[] body = JSON.writeValueAsBytes(ErrorResponse.of(code, correlationId));
        DataBuffer buffer = response.bufferFactory().wrap(body);
        return response.writeWith(Mono.just(buffer));
    }
}
