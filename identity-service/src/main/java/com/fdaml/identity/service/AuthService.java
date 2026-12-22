package com.fdaml.identity.service;

import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.identity.config.IdentityProperties;
import com.fdaml.identity.dto.TokenResponse;
import com.fdaml.identity.dto.UserProfile;
import com.fdaml.identity.entity.RefreshToken;
import com.fdaml.identity.entity.UserAccount;
import com.fdaml.identity.entity.UserSession;
import com.fdaml.identity.events.IdentityAudit;
import com.fdaml.identity.repository.RefreshTokenRepository;
import com.fdaml.identity.repository.UserAccountRepository;
import com.fdaml.identity.repository.UserSessionRepository;
import com.fdaml.identity.security.JwtService;
import com.fdaml.identity.security.TokenHasher;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

/**
 * Login, refresh-token rotation and logout (§4.8, §16).
 *
 * <ul>
 *   <li>Wrong password and locked/disabled accounts give the same 401, so callers cannot probe accounts.</li>
 *   <li>Each refresh token works once. Presenting a used token again revokes the whole session (theft signal).</li>
 * </ul>
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserAccountRepository users;
    private final UserSessionRepository sessions;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final IdentityProperties properties;
    private final Clock clock;
    private final LoginAttemptRecorder attempts;
    private final IdentityAudit audit;
    /** Checked when the username is unknown so the response time matches a real BCrypt check. */
    private final String dummyHash;

    public AuthService(UserAccountRepository users, UserSessionRepository sessions,
                       RefreshTokenRepository refreshTokens, PasswordEncoder passwordEncoder, JwtService jwtService,
                       IdentityProperties properties, Clock clock, LoginAttemptRecorder attempts,
                       IdentityAudit audit) {
        this.users = users;
        this.sessions = sessions;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.properties = properties;
        this.clock = clock;
        this.attempts = attempts;
        this.audit = audit;
        this.dummyHash = passwordEncoder.encode(TokenHasher.newOpaqueToken());
    }

    /** Result of login or refresh: the body for the client plus the new raw refresh token for the cookie. */
    public record AuthResult(TokenResponse body, String refreshToken) {
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AuthResult login(String username, String password) {
        Instant now = clock.instant();
        UserAccount user = users.findByUsername(username.trim()).orElse(null);
        if (user == null) {
            passwordEncoder.matches(password, dummyHash);
            log.info("Login failed: unknown username");
            audit.loginFailed(null, "UNKNOWN_USER");
            throw invalidCredentials();
        }
        if (!user.isActive()) {
            log.info("Login refused for {}: account {}", user.getUserId(), user.getStatus());
            audit.loginFailed(user, "ACCOUNT_" + user.getStatus());
            throw invalidCredentials();
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            boolean locked = attempts.recordFailure(user.getId(), properties.security().maxFailedLogins(), now);
            log.info("Login failed for {}: bad password", user.getUserId());
            audit.loginFailed(user, "BAD_PASSWORD");
            if (locked) {
                audit.accountLocked(user);
            }
            throw invalidCredentials();
        }
        user.recordSuccessfulLogin(now);
        UserSession session = sessions.save(new UserSession(UUID.randomUUID().toString(), user, now,
                now.plus(properties.security().refresh().ttl())));
        log.info("Login succeeded for {} (session {})", user.getUserId(), session.getSessionId());
        audit.loginSucceeded(user);
        return issue(session, now);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AuthResult refresh(String rawRefreshToken) {
        Instant now = clock.instant();
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new ApiException(ErrorCode.UNAUTHENTICATED);
        }
        RefreshToken token = refreshTokens.findByTokenHash(TokenHasher.sha256(rawRefreshToken))
                .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
        UserSession session = token.getSession();
        if (token.isUsed()) {
            session.revoke("REFRESH_TOKEN_REUSE", now);
            log.warn("Refresh token reuse detected; session {} revoked", session.getSessionId());
            audit.sessionRevoked(session.getUser(), "REFRESH_TOKEN_REUSE");
            throw new ApiException(ErrorCode.UNAUTHENTICATED);
        }
        if (token.isExpired(now) || !session.isUsable(now) || !session.getUser().isActive()) {
            throw new ApiException(ErrorCode.UNAUTHENTICATED);
        }
        token.markUsed(now);
        session.touch(now);
        return issue(session, now);
    }

    /** Revokes the session behind the refresh token. Unknown or missing tokens are ignored (logout is idempotent). */
    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        refreshTokens.findByTokenHash(TokenHasher.sha256(rawRefreshToken)).ifPresent(token -> {
            UserSession session = token.getSession();
            if (session.getRevokedAt() == null) {
                session.revoke("LOGOUT", clock.instant());
                log.info("Logout: session {} revoked", session.getSessionId());
                audit.logout(session.getUser());
            }
        });
    }

    @Transactional(readOnly = true)
    public UserProfile currentUser(String userId) {
        return users.findByUserId(userId)
                .filter(UserAccount::isActive)
                .map(UserProfile::from)
                .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
    }

    private AuthResult issue(UserSession session, Instant now) {
        String raw = TokenHasher.newOpaqueToken();
        Instant expiresAt = session.getExpiresAt();
        refreshTokens.save(new RefreshToken(session, TokenHasher.sha256(raw), now, expiresAt));
        UserAccount user = session.getUser();
        JwtService.IssuedToken access = jwtService.issueAccessToken(user, session.getSessionId());
        TokenResponse body = new TokenResponse(access.value(), "Bearer", access.expiresInSeconds(),
                access.expiresAt(), UserProfile.from(user));
        return new AuthResult(body, raw);
    }

    private static ApiException invalidCredentials() {
        return new ApiException(ErrorCode.INVALID_CREDENTIALS);
    }

    /** Failed attempts are counted in their own transaction so they stick even though login then fails. */
    @Service
    public static class LoginAttemptRecorder {

        private final UserAccountRepository users;

        public LoginAttemptRecorder(UserAccountRepository users) {
            this.users = users;
        }

        /** Returns true when this failure locked the account. */
        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public boolean recordFailure(Long userDbId, int maxFailedLogins, Instant now) {
            return users.findById(userDbId).map(u -> {
                boolean wasActive = u.isActive();
                u.recordFailedLogin(maxFailedLogins, now);
                return wasActive && !u.isActive();
            }).orElse(false);
        }
    }
}
