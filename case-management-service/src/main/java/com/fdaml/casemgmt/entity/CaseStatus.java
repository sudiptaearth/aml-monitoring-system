package com.fdaml.casemgmt.entity;

/** Case states from the case study (§8). The allowed moves between them are in {@code rules.CaseTransition}. */
public enum CaseStatus {
    NEW,
    ASSIGNED,
    UNDER_INVESTIGATION,
    INFORMATION_REQUESTED,
    ESCALATED,
    PENDING_APPROVAL,
    CLOSED_REVIEWED,
    REOPENED
}
