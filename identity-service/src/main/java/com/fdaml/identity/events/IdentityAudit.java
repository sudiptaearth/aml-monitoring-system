package com.fdaml.identity.events;

import com.fdaml.common.events.AuditEventV1;
import com.fdaml.common.web.CorrelationId;
import com.fdaml.identity.entity.UserAccount;
import java.time.Clock;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

/**
 * The identity audit vocabulary (§4.7, §10). Records who signed in, failed, was locked or signed out.
 * Never includes passwords, tokens or the typed username of an unknown account.
 */
@Component
public class IdentityAudit {

    public static final String LOGIN_SUCCEEDED = "LOGIN_SUCCEEDED";
    public static final String LOGIN_FAILED = "LOGIN_FAILED";
    public static final String ACCOUNT_LOCKED = "ACCOUNT_LOCKED";
    public static final String LOGOUT = "LOGOUT";
    public static final String SESSION_REVOKED = "SESSION_REVOKED";
    public static final String USER_ROLES_CHANGED = "USER_ROLES_CHANGED";
    public static final String USER_STATUS_CHANGED = "USER_STATUS_CHANGED";

    private static final String ENTITY_USER = "USER";
    private static final String UNKNOWN = "UNKNOWN";

    private final AuditPublisher publisher;
    private final Clock clock;

    public IdentityAudit(AuditPublisher publisher, Clock clock) {
        this.publisher = publisher;
        this.clock = clock;
    }

    public void loginSucceeded(UserAccount user) {
        send(user, LOGIN_SUCCEEDED, "SUCCESS", null);
    }

    public void loginFailed(UserAccount userOrNull, String reasonCode) {
        send(userOrNull, LOGIN_FAILED, "FAILURE", reasonCode);
    }

    public void accountLocked(UserAccount user) {
        send(user, ACCOUNT_LOCKED, "SUCCESS", "TOO_MANY_FAILED_LOGINS");
    }

    public void logout(UserAccount user) {
        send(user, LOGOUT, "SUCCESS", null);
    }

    public void sessionRevoked(UserAccount user, String reasonCode) {
        send(user, SESSION_REVOKED, "SUCCESS", reasonCode);
    }

    /** An administrator changed another user's roles or status. The actor is the admin; the target is the user. */
    public void adminChange(String adminUserId, String adminRoles, String action, UserAccount target, String outcome,
                            String reasonCode) {
        publisher.publish(new AuditEventV1(adminUserId, adminRoles, action, ENTITY_USER, target.getUserId(),
                clock.instant(), MDC.get(CorrelationId.MDC_KEY), outcome, reasonCode));
    }

    private void send(UserAccount user, String action, String outcome, String reasonCode) {
        String actorId = user != null ? user.getUserId() : UNKNOWN;
        String actorRole = user != null ? String.join(",", user.roleCodes()) : null;
        publisher.publish(new AuditEventV1(actorId, actorRole, action, ENTITY_USER, actorId, clock.instant(),
                MDC.get(CorrelationId.MDC_KEY), outcome, reasonCode));
    }
}
