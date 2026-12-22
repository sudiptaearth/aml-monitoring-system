-- What monitoring concluded for this transaction: MATCHED or NO_MATCH, empty until it has been checked.
ALTER TABLE transactions ADD COLUMN monitoring_outcome VARCHAR(20);
CREATE INDEX idx_txn_outcome_time ON transactions (monitoring_outcome, event_time);
