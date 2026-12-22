package com.fdaml.audit.security;

import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Who may see which audit records (§16 permission matrix, "View audit records").
 * <ul>
 *   <li>Auditor, Compliance Manager, Compliance Admin: all records.</li>
 *   <li>AML Analyst, Senior Investigator: "Limited" = only records where they are the actor.</li>
 *   <li>Everyone else: no access (403).</li>
 * </ul>
 */
public final class AuditAccess {

    public static final Set<String> FULL = Set.of("ROLE_AUDITOR", "ROLE_COMPLIANCE_MANAGER", "ROLE_COMPLIANCE_ADMIN");
    public static final Set<String> LIMITED = Set.of("ROLE_AML_ANALYST", "ROLE_SENIOR_INVESTIGATOR");

    private AuditAccess() {
    }

    public static boolean hasFullAccess(Authentication auth) {
        return auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).anyMatch(FULL::contains);
    }

    public static String userId(Authentication auth) {
        return auth.getPrincipal() instanceof Jwt jwt ? jwt.getSubject() : auth.getName();
    }
}
