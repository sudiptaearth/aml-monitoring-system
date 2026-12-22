package com.fdaml.casemgmt.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "fdaml.cases")
public record CaseProperties(List<Assignee> assignees) {

    public record Assignee(String userId, String displayName, String role) {
    }
}
