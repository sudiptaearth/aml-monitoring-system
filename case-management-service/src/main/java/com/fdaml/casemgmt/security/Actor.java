package com.fdaml.casemgmt.security;

import java.util.List;
import org.springframework.security.oauth2.jwt.Jwt;

/** The signed-in user behind a request, taken from the validated access token. */
public record Actor(String userId, String name, List<String> roles) {

    public static final String ANALYST = "AML_ANALYST";
    public static final String SENIOR = "SENIOR_INVESTIGATOR";
    public static final String MANAGER = "COMPLIANCE_MANAGER";

    public static Actor from(Jwt jwt) {
        String name = jwt.getClaimAsString("name");
        List<String> roles = jwt.getClaimAsStringList("roles");
        return new Actor(jwt.getSubject(), name == null ? jwt.getSubject() : name, roles == null ? List.of() : roles);
    }

    public boolean isManager() {
        return roles.contains(MANAGER);
    }

    /** Senior investigators and managers review other people's cases. */
    public boolean isReviewer() {
        return isManager() || roles.contains(SENIOR);
    }

    /** The form the audit trail stores: comma-separated role codes. */
    public String roleList() {
        return String.join(",", roles);
    }
}
