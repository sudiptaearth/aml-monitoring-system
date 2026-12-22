package com.fdaml.identity.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "users")
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Public, stable identifier used in tokens, audit records and APIs (never the database id). */
    @Column(name = "user_id", nullable = false, length = 40, unique = true)
    private String userId;

    @Column(nullable = false, length = 80, unique = true)
    private String username;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(length = 160)
    private String email;

    @Column(length = 60)
    private String team;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserStatus status;

    @Column(name = "mfa_enabled", nullable = false)
    private boolean mfaEnabled;

    @Column(name = "failed_login_count", nullable = false)
    private int failedLoginCount;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<Role> roles = new LinkedHashSet<>();

    protected UserAccount() {
    }

    public UserAccount(String userId, String username, String displayName, String email, String team,
                       String passwordHash, Set<Role> roles, Instant now) {
        this.userId = userId;
        this.username = username;
        this.displayName = displayName;
        this.email = email;
        this.team = team;
        this.passwordHash = passwordHash;
        this.status = UserStatus.ACTIVE;
        this.roles = new LinkedHashSet<>(roles);
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void recordSuccessfulLogin(Instant now) {
        failedLoginCount = 0;
        lastLoginAt = now;
        updatedAt = now;
    }

    /** Counts a failed password attempt and locks the account once the limit is reached. */
    public void recordFailedLogin(int maxFailedLogins, Instant now) {
        failedLoginCount++;
        if (failedLoginCount >= maxFailedLogins) {
            status = UserStatus.LOCKED;
        }
        updatedAt = now;
    }

    public void replaceRoles(Set<Role> newRoles, Instant now) {
        roles.clear();
        roles.addAll(newRoles);
        updatedAt = now;
    }

    /** Admin status change. Re-activating also clears the failed-login counter. */
    public void changeStatus(UserStatus newStatus, Instant now) {
        status = newStatus;
        if (newStatus == UserStatus.ACTIVE) {
            failedLoginCount = 0;
        }
        updatedAt = now;
    }

    public long getVersion() {
        return version;
    }

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    public List<String> roleCodes() {
        return roles.stream().map(Role::getCode).sorted().toList();
    }

    public Long getId() {
        return id;
    }

    public String getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getEmail() {
        return email;
    }

    public String getTeam() {
        return team;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public UserStatus getStatus() {
        return status;
    }

    public boolean isMfaEnabled() {
        return mfaEnabled;
    }

    public int getFailedLoginCount() {
        return failedLoginCount;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public Set<Role> getRoles() {
        return roles;
    }
}
