package com.fdaml.monitoring.entity;

/** The detection logic a rule uses. Each type has one evaluator in {@code com.fdaml.monitoring.rules}. */
public enum RuleType {
    HIGH_VALUE, STRUCTURING, RAPID_MOVEMENT
}
