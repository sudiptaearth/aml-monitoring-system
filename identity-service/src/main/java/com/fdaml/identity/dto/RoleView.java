package com.fdaml.identity.dto;

import com.fdaml.identity.entity.Role;

public record RoleView(String code, String name, String description) {

    public static RoleView from(Role r) {
        return new RoleView(r.getCode(), r.getName(), r.getDescription());
    }
}
