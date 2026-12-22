# ADR 0002: Kafka in KRaft mode as the event broker

- Status: Accepted (2026-12-21)

## Context
§3 and §19 allow Kafka or RabbitMQ for transaction, alert and case lifecycle events. Monitoring needs replay,
event-time windows and idempotent reprocessing (§6, §18 replay tests).

## Decision
Use Apache Kafka 4.1.1 in single-node KRaft mode (no ZooKeeper) in Docker Compose. Topic names live in
`common-lib` (`com.fdaml.common.events.Topics`). Events are versioned JSON envelopes (for example `TransactionReceived.v1`).
Auto topic creation is off; `kafka-init` creates topics explicitly.

## Consequences
- Consumers can rewind offsets to replay, which the replay and resilience tests rely on.
- A single broker has no redundancy; that is acceptable for a training build and called out in the deployment guide.
- Phase 6 adds a dead-letter topic and retry policy.
