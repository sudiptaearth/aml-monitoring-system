package com.fdaml.casemgmt.controller;

import com.fdaml.casemgmt.dto.PageResponse;
import com.fdaml.casemgmt.entity.CaseNotification;
import com.fdaml.casemgmt.repository.CaseNotificationRepository;
import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import java.time.Clock;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
@PreAuthorize("hasAnyRole('AML_ANALYST','SENIOR_INVESTIGATOR','COMPLIANCE_MANAGER')")
public class NotificationController {
    private final CaseNotificationRepository notifications;
    private final Clock clock;

    public NotificationController(CaseNotificationRepository notifications, Clock clock) {
        this.notifications = notifications;
        this.clock = clock;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public PageResponse<CaseNotification> list(@AuthenticationPrincipal Jwt jwt,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(notifications.findByRecipientId(jwt.getSubject(),
                PageRequest.of(Math.max(0, page), Math.clamp(size, 1, 100), Sort.by(Sort.Direction.DESC, "id"))));
    }

    @PostMapping("/{id}/read")
    @Transactional
    public CaseNotification markRead(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        CaseNotification notification = notifications.findByIdAndRecipientId(id, jwt.getSubject())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        notification.markRead(clock.instant());
        return notification;
    }
}
