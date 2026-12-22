package com.fdaml.identity.controller;

import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.identity.config.IdentityProperties;
import com.fdaml.identity.dto.LoginRequest;
import com.fdaml.identity.dto.TokenResponse;
import com.fdaml.identity.dto.UserProfile;
import com.fdaml.identity.security.TokenHasher;
import com.fdaml.identity.service.AuthService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authentication endpoints (§13): login, refresh, logout, me.
 *
 * <p>Cookies:
 * <ul>
 *   <li>{@code fdaml_refresh}: refresh token, HttpOnly, SameSite=Strict, path /api/v1/auth.</li>
 *   <li>{@code XSRF-TOKEN}: readable by the portal, which echoes it in {@code X-XSRF-TOKEN} on refresh and
 *       logout (double-submit CSRF check, because those two endpoints authenticate from a cookie).</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    static final String REFRESH_COOKIE = "fdaml_refresh";
    static final String XSRF_COOKIE = "XSRF-TOKEN";
    static final String XSRF_HEADER = "X-XSRF-TOKEN";
    private static final String REFRESH_PATH = "/api/v1/auth";

    private final AuthService authService;
    private final IdentityProperties.Refresh refreshConfig;

    public AuthController(AuthService authService, IdentityProperties properties) {
        this.authService = authService;
        this.refreshConfig = properties.security().refresh();
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request,
                                               HttpServletResponse response) {
        AuthService.AuthResult result = authService.login(request.username(), request.password());
        return withCookies(result, response);
    }

    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
            @CookieValue(name = XSRF_COOKIE, required = false) String xsrfCookie,
            @RequestHeader(name = XSRF_HEADER, required = false) String xsrfHeader,
            HttpServletResponse response) {
        if (refreshToken == null || refreshToken.isBlank()) {
            // No session cookie at all (first visit): plain 401, nothing to protect with CSRF yet.
            throw new ApiException(ErrorCode.UNAUTHENTICATED);
        }
        requireCsrf(xsrfCookie, xsrfHeader);
        AuthService.AuthResult result = authService.refresh(refreshToken);
        return withCookies(result, response);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
            @CookieValue(name = XSRF_COOKIE, required = false) String xsrfCookie,
            @RequestHeader(name = XSRF_HEADER, required = false) String xsrfHeader,
            HttpServletResponse response) {
        if (refreshToken != null) {
            requireCsrf(xsrfCookie, xsrfHeader);
            authService.logout(refreshToken);
        }
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie("", Duration.ZERO).toString());
        response.addHeader(HttpHeaders.SET_COOKIE, xsrfCookie("", Duration.ZERO).toString());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public UserProfile me(@AuthenticationPrincipal Jwt jwt) {
        return authService.currentUser(jwt.getSubject());
    }

    private ResponseEntity<TokenResponse> withCookies(AuthService.AuthResult result, HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie(result.refreshToken(), refreshConfig.ttl()).toString());
        response.addHeader(HttpHeaders.SET_COOKIE,
                xsrfCookie(TokenHasher.newOpaqueToken(), refreshConfig.ttl()).toString());
        response.addHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        return ResponseEntity.ok(result.body());
    }

    private static void requireCsrf(String cookie, String header) {
        if (!TokenHasher.safeEquals(cookie, header)) {
            throw new ApiException(ErrorCode.CSRF_TOKEN_INVALID);
        }
    }

    private ResponseCookie refreshCookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(refreshConfig.cookieSecure())
                .sameSite("Strict")
                .path(REFRESH_PATH)
                .maxAge(maxAge)
                .build();
    }

    private ResponseCookie xsrfCookie(String value, Duration maxAge) {
        return ResponseCookie.from(XSRF_COOKIE, value)
                .httpOnly(false)
                .secure(refreshConfig.cookieSecure())
                .sameSite("Strict")
                .path("/")
                .maxAge(maxAge)
                .build();
    }
}
