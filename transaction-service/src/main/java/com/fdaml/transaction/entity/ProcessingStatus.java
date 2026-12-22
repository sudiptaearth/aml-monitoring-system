package com.fdaml.transaction.entity;

/**
 * Where a stored transaction is in the pipeline (§6, FR-TXN-5).
 * <ul>
 *   <li>RECEIVED: accepted by the API, not yet checked (reserved; this service validates before it stores).</li>
 *   <li>VALIDATED: stored after validation and normalisation; {@code TransactionReceived} not yet confirmed sent.</li>
 *   <li>MONITORING_PENDING: {@code TransactionReceived} delivered to Kafka; waiting for the monitoring service.</li>
 *   <li>MONITORED: the monitoring service recorded a result, kept in {@code monitoringOutcome}.</li>
 *   <li>QUARANTINED / FAILED: kept for completeness; invalid events go to {@code ingestion_errors} instead.</li>
 * </ul>
 */
public enum ProcessingStatus {
    RECEIVED, VALIDATED, MONITORING_PENDING, MONITORED, QUARANTINED, FAILED
}
