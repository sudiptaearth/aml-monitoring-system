package com.fdaml.casemgmt.controller;

import com.fdaml.casemgmt.dto.PageResponse;
import com.fdaml.casemgmt.dto.TaskReminder;
import com.fdaml.casemgmt.security.Actor;
import com.fdaml.casemgmt.service.CaseService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tasks")
@PreAuthorize("hasAnyRole('AML_ANALYST','SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER')")
public class TaskController {
    private final CaseService service;

    public TaskController(CaseService service) {
        this.service = service;
    }

    @GetMapping("/reminders")
    public PageResponse<TaskReminder> reminders(@AuthenticationPrincipal Jwt jwt,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return service.reminders(Actor.from(jwt), page, size);
    }
}
