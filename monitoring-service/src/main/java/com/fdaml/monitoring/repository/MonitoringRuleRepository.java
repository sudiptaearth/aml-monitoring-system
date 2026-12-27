package com.fdaml.monitoring.repository;

import com.fdaml.monitoring.entity.MonitoringRule;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MonitoringRuleRepository extends JpaRepository<MonitoringRule, Long> {
    boolean existsByRuleCode(String ruleCode);
}
