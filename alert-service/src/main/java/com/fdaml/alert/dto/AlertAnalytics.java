package com.fdaml.alert.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record AlertAnalytics(Instant asOf, List<Daily> daily) {
    public record Daily(LocalDate date, long created) {
    }
}
