package com.fdaml.identity.service;

import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.identity.dto.AdminChangeReason;
import com.fdaml.identity.dto.AdminUserView;
import com.fdaml.identity.dto.RoleView;
import com.fdaml.identity.entity.Role;
import com.fdaml.identity.entity.UserAccount;
import com.fdaml.identity.entity.UserStatus;
import com.fdaml.identity.events.IdentityAudit;
import com.fdaml.identity.repository.RoleRepository;
import com.fdaml.identity.repository.UserAccountRepository;
import com.fdaml.identity.repository.UserSessionRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * User and role administration (§12 page 18, §16 "Manage user roles: Admin only").
 * Every change is audited with the admin as actor and the user as target. Admins cannot change their own
 * roles or status (no self-escalation or self-lockout). A change revokes the user's sessions so new roles
 * apply at their next sign-in.
 */
@Service
public class UserAdminService {

    private final UserAccountRepository users;
    private final RoleRepository roles;
    private final UserSessionRepository sessions;
    private final IdentityAudit audit;
    private final Clock clock;

    public UserAdminService(UserAccountRepository users, RoleRepository roles, UserSessionRepository sessions,
                            IdentityAudit audit, Clock clock) {
        this.users = users;
        this.roles = roles;
        this.sessions = sessions;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<AdminUserView> listUsers() {
        return users.findAll(Sort.by("username")).stream().map(AdminUserView::from).toList();
    }

    @Transactional(readOnly = true)
    public List<RoleView> listRoles() {
        return roles.findAll(Sort.by("id")).stream().map(RoleView::from).toList();
    }

    @Transactional
    public AdminUserView changeRoles(Admin admin, String targetUserId, List<String> roleCodes,
                                     AdminChangeReason reason) {
        UserAccount target = find(targetUserId);
        refuseSelfChange(admin, target, IdentityAudit.USER_ROLES_CHANGED, reason);
        Set<Role> newRoles = new LinkedHashSet<>();
        for (String code : roleCodes) {
            newRoles.add(roles.findByCode(code).orElseThrow(() -> new ApiException(ErrorCode.VALIDATION_FAILED,
                    "Unknown role")));
        }
        Instant now = clock.instant();
        target.replaceRoles(newRoles, now);
        revokeSessions(target, now);
        audit.adminChange(admin.userId(), admin.roles(), IdentityAudit.USER_ROLES_CHANGED, target, "SUCCESS",
                reason.name());
        return AdminUserView.from(target);
    }

    @Transactional
    public AdminUserView changeStatus(Admin admin, String targetUserId, UserStatus status, AdminChangeReason reason) {
        UserAccount target = find(targetUserId);
        refuseSelfChange(admin, target, IdentityAudit.USER_STATUS_CHANGED, reason);
        Instant now = clock.instant();
        target.changeStatus(status, now);
        if (status != UserStatus.ACTIVE) {
            revokeSessions(target, now);
        }
        audit.adminChange(admin.userId(), admin.roles(), IdentityAudit.USER_STATUS_CHANGED, target, "SUCCESS",
                reason.name() + ":" + status.name());
        return AdminUserView.from(target);
    }

    private UserAccount find(String userId) {
        return users.findByUserId(userId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
    }

    private void refuseSelfChange(Admin admin, UserAccount target, String action, AdminChangeReason reason) {
        if (admin.userId().equals(target.getUserId())) {
            audit.adminChange(admin.userId(), admin.roles(), action, target, "DENIED", "SELF_CHANGE_NOT_ALLOWED");
            throw new ApiException(ErrorCode.BUSINESS_RULE_VIOLATION,
                    "Administrators cannot change their own access");
        }
    }

    private void revokeSessions(UserAccount user, Instant now) {
        sessions.findByUserAndRevokedAtIsNull(user).forEach(s -> s.revoke("ACCESS_CHANGED", now));
    }

    /** The signed-in administrator, taken from the access token. */
    public record Admin(String userId, String roles) {
    }
}
