package com.fdaml.monitoring.entity;

/**
 * Rule lifecycle (§7). An ACTIVE version is evaluated from its effective date; a RETIRED one still applies to
 * transactions dated within its own period. The others are never evaluated.
 */
public enum RuleStatus {
    DRAFT, PENDING_APPROVAL, ACTIVE, RETIRED, REJECTED
}
