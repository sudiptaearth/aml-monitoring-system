package com.fdaml.alert.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "fdaml.alert")
public record AlertProperties(List<Assignee> assignees) {

    public record Assignee(String userId, String displayName, String role) {
    }
}
