package com.fdaml.identity.config;

import com.fdaml.identity.entity.Role;
import com.fdaml.identity.entity.UserAccount;
import com.fdaml.identity.repository.RoleRepository;
import com.fdaml.identity.repository.UserAccountRepository;
import java.time.Clock;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds one synthetic demo user per role when {@code fdaml.demo.seed-users=true} (Docker Compose turns it on).
 * Existing users are left alone, so restarts are safe. All names are fictional (§22: synthetic data only).
 */
@Component
@ConditionalOnProperty(prefix = "fdaml.demo", name = "seed-users", havingValue = "true")
public class DemoUserSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoUserSeeder.class);

    record DemoUser(String userId, String username, String displayName, String team, String role) {
    }

    static final List<DemoUser> DEMO_USERS = List.of(
            new DemoUser("USR-001", "admin", "Asha Admin", "Compliance Ops", "COMPLIANCE_ADMIN"),
            new DemoUser("USR-101", "analyst", "Arjun Analyst", "AML Team A", "AML_ANALYST"),
            new DemoUser("USR-102", "investigator", "Ira Investigator", "AML Team A", "SENIOR_INVESTIGATOR"),
            new DemoUser("USR-103", "mlro", "Meera Manager", "Compliance", "COMPLIANCE_MANAGER"),
            new DemoUser("USR-104", "fraud", "Farhan Fraud", "Fraud Team", "FRAUD_ANALYST"),
            new DemoUser("USR-105", "auditor", "Anil Auditor", "Internal Audit", "AUDITOR"),
            new DemoUser("USR-106", "viewer", "Vani Viewer", "Management", "READ_ONLY_MANAGEMENT"));

    private final UserAccountRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;
    private final IdentityProperties properties;
    private final Clock clock;

    public DemoUserSeeder(UserAccountRepository users, RoleRepository roles, PasswordEncoder passwordEncoder,
                          IdentityProperties properties, Clock clock) {
        this.users = users;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String hash = null;
        int created = 0;
        for (DemoUser demo : DEMO_USERS) {
            if (users.existsByUsername(demo.username())) {
                continue;
            }
            if (hash == null) {
                hash = passwordEncoder.encode(properties.demo().password());
            }
            Role role = roles.findByCode(demo.role())
                    .orElseThrow(() -> new IllegalStateException("Role missing: " + demo.role()));
            users.save(new UserAccount(demo.userId(), demo.username(), demo.displayName(),
                    demo.username() + "@example.test", demo.team(), hash, Set.of(role), clock.instant()));
            created++;
        }
        if (created > 0) {
            log.info("Seeded {} demo users (see RUNNING.md for sign-in details)", created);
        }
    }
}
