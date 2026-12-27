package com.fdaml.casemgmt.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record CaseAnalytics(Instant asOf, List<Daily> daily, Ageing ageing) {
    public record Daily(LocalDate date, long opened, long closures) {
    }

    public record Ageing(long under7Days, long days7To30, long days30To90, long days90AndOver) {
    }
}
