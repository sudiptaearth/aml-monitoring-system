package com.fdaml.casemgmt.dto;

/**
 * Counts for the Overview, without customer data. For an analyst they cover the cases that analyst can open;
 * for everyone else, all cases.
 */
public record CaseCounts(long open, long unassigned, long pendingApproval, long closed, long mine) {
}
