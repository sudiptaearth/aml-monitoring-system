package com.fdaml.common.events;

/**
 * Kafka topic names. The flow follows the case study deployment topology (§19):
 * transaction service, then monitoring, then alerts, then cases; every service also publishes audit events.
 */
public final class Topics {

    public static final String TRANSACTIONS_RECEIVED = "fdaml.transactions.received.v1";
    /** {@link TransactionMonitoredV1}: monitoring finished with a transaction, whether or not a rule matched. */
    public static final String TRANSACTIONS_MONITORED = "fdaml.transactions.monitored.v1";
    public static final String MONITORING_RESULTS = "fdaml.monitoring.results.v1";
    public static final String ALERTS_CREATED = "fdaml.alerts.created.v1";
    /** {@link CaseAlertLinkedV1} and {@link CaseStatusChangedV1}, keyed by case id so one case stays in order. */
    public static final String CASES_STATUS_CHANGED = "fdaml.cases.status-changed.v1";
    public static final String AUDIT_EVENTS = "fdaml.audit.events.v1";

    private Topics() {
    }
}
