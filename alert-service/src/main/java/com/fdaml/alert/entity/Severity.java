package com.fdaml.alert.entity;

/** Lowest first: the position is stored as the sort rank, so only ever add at the right place with a migration. */
public enum Severity {
    INFORMATIONAL, MEDIUM, HIGH, CRITICAL
}
