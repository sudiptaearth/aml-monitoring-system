package com.fdaml.alert.entity;

import java.util.EnumSet;
import java.util.Set;

/** Alert lifecycle (§7). New matches only join alerts that are still open. */
public enum AlertStatus {
    NEW, IN_REVIEW, ESCALATED, LINKED_TO_CASE, CLOSED_FALSE_POSITIVE, CLOSED_NO_CONCERN, CLOSED_WITH_CASE;

    public static final Set<AlertStatus> OPEN = EnumSet.of(NEW, IN_REVIEW, ESCALATED, LINKED_TO_CASE);
}
