package com.fdaml.casemgmt.dto;

import com.fdaml.casemgmt.entity.CaseFile;
import com.fdaml.casemgmt.entity.CasePriority;
import com.fdaml.casemgmt.entity.CaseStatus;
import java.time.Instant;

/** One row of the case queue. */
public record CaseSummary(String caseId, String title, String customerId, CasePriority priority, CaseStatus status,
                          String ownerId, String ownerName, String createdBy, String createdByName,
                          Instant createdAt, Instant updatedAt, long version) {

    public static CaseSummary from(CaseFile c) {
        return new CaseSummary(c.getCaseId(), c.getTitle(), c.getCustomerId(), c.getPriority(), c.getStatus(),
                c.getOwnerId(), c.getOwnerName(), c.getCreatedBy(), c.getCreatedByName(), c.getCreatedAt(),
                c.getUpdatedAt(), c.getVersion());
    }
}
