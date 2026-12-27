package com.fdaml.reporting.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

@Service
public class DashboardService {
    private static final Set<String> CASE_ROLES = Set.of("ROLE_AML_ANALYST", "ROLE_SENIOR_INVESTIGATOR",
            "ROLE_COMPLIANCE_MANAGER", "ROLE_AUDITOR", "ROLE_READ_ONLY_MANAGEMENT", "ROLE_COMPLIANCE_ADMIN");
    private final DashboardSummaryClient client;

    public DashboardService(DashboardSummaryClient client) {
        this.client = client;
    }

    public Map<String, Object> summary(JwtAuthenticationToken authentication) {
        String token = authentication.getToken().getTokenValue();
        Map<String, Object> result = new LinkedHashMap<>();
        List<String> unavailable = new ArrayList<>();
        add(result, unavailable, "alerts", client.alerts(token));
        if (authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).anyMatch(CASE_ROLES::contains)) {
            add(result, unavailable, "cases", client.cases(token));
        }
        add(result, unavailable, "transactions", client.transactions(token));
        result.put("unavailableSections", unavailable);
        return result;
    }

    private static void add(Map<String, Object> result, List<String> unavailable, String name, Optional<?> value) {
        if (value.isPresent()) {
            result.put(name, value.get());
        } else {
            unavailable.add(name);
        }
    }
}
