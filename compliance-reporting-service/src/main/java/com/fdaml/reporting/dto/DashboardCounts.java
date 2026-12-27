package com.fdaml.reporting.dto;

import java.util.Map;

public final class DashboardCounts {

    private DashboardCounts() {
    }

    private static boolean valid(Long... counts) {
        for (Long count : counts) {
            if (count == null || count < 0) {
                return false;
            }
        }
        return true;
    }

    public record Alerts(Long total, Long open, Long unassigned, Long linkedToCase, Long closed,
                         Map<String, Long> openBySeverity) {
        public boolean valid() {
            return DashboardCounts.valid(total, open, unassigned, linkedToCase, closed)
                    && openBySeverity != null && openBySeverity.values().stream().allMatch(v -> v != null && v >= 0);
        }
    }

    public record Cases(Long open, Long unassigned, Long pendingApproval, Long closed, Long mine) {
        public boolean valid() {
            return DashboardCounts.valid(open, unassigned, pendingApproval, closed, mine);
        }
    }

    public record Transactions(Long total, Long monitored, Long matched, Long waiting, Long quarantined) {
        public boolean valid() {
            return DashboardCounts.valid(total, monitored, matched, waiting, quarantined);
        }
    }
}
