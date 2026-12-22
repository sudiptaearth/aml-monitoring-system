package com.fdaml.casemgmt.dto;

import com.fdaml.casemgmt.entity.CasePriority;
import com.fdaml.casemgmt.entity.CaseStatus;

/**
 * Filters of the case queue. {@code owner} is a user id, {@code me} or {@code unassigned}; {@code open} is true for
 * cases that are not closed, false for closed ones, null for both.
 */
public record CaseSearchCriteria(CaseStatus status, Boolean open, CasePriority priority, String owner,
                                 String alertId) {
}
