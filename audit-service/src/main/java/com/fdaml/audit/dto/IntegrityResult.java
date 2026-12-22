package com.fdaml.audit.dto;

import com.fdaml.audit.entity.AuditIntegrityCheck;
import java.time.Instant;

public record IntegrityResult(Instant checkedAt, long eventsChecked, boolean valid, String firstInvalidAuditEventId) {

    public static IntegrityResult from(AuditIntegrityCheck c) {
        return new IntegrityResult(c.getCheckedAt(), c.getEventsChecked(), c.isValid(), c.getFirstInvalidId());
    }
}
