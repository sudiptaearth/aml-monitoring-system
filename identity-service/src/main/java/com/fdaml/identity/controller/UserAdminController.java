package com.fdaml.identity.controller;

import com.fdaml.identity.dto.AdminUserView;
import com.fdaml.identity.dto.RoleView;
import com.fdaml.identity.dto.UpdateRolesRequest;
import com.fdaml.identity.dto.UpdateStatusRequest;
import com.fdaml.identity.security.JwtService;
import com.fdaml.identity.service.UserAdminService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Users & Roles administration API. Compliance Administrators only (§16). */
@RestController
@PreAuthorize("hasRole('COMPLIANCE_ADMIN')")
public class UserAdminController {

    private final UserAdminService service;

    public UserAdminController(UserAdminService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/users")
    public List<AdminUserView> users() {
        return service.listUsers();
    }

    @GetMapping("/api/v1/roles")
    public List<RoleView> roles() {
        return service.listRoles();
    }

    @PutMapping("/api/v1/users/{userId}/roles")
    public AdminUserView changeRoles(@PathVariable String userId, @Valid @RequestBody UpdateRolesRequest request,
                                     @AuthenticationPrincipal Jwt jwt) {
        return service.changeRoles(admin(jwt), userId, request.roles(), request.reasonCode());
    }

    @PutMapping("/api/v1/users/{userId}/status")
    public AdminUserView changeStatus(@PathVariable String userId, @Valid @RequestBody UpdateStatusRequest request,
                                      @AuthenticationPrincipal Jwt jwt) {
        return service.changeStatus(admin(jwt), userId, request.status(), request.reasonCode());
    }

    private static UserAdminService.Admin admin(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList(JwtService.ROLES_CLAIM);
        return new UserAdminService.Admin(jwt.getSubject(), roles == null ? null : String.join(",", roles));
    }
}
