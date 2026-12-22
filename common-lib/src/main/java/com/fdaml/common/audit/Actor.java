package com.fdaml.common.audit;

import java.util.List;
import java.util.Map;

/** The signed-in user behind a request, built from the claims of the validated access token. */
public record Actor(String userId, String name, List<String> roles) {

    public static Actor of(String subject, Map<String, Object> claims) {
        List<String> roles = claims.get("roles") instanceof List<?> list
                ? list.stream().map(String::valueOf).toList() : List.of();
        return new Actor(subject, claims.get("name") instanceof String name ? name : subject, roles);
    }

    public boolean hasAnyRole(String... wanted) {
        return List.of(wanted).stream().anyMatch(roles::contains);
    }

    /** The form the audit trail stores: comma-separated role codes. */
    public String roleList() {
        return String.join(",", roles);
    }
}
