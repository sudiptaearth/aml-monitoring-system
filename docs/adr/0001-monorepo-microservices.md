# ADR 0001: One monorepo with Maven multi-module microservices

- Status: Accepted (2026-12-21)

## Context
The case study (§3, §15) asks for ten Spring Boot services plus a React portal. One developer builds it, and every
phase touches several services and the shared event schemas at once.

## Decision
Keep everything in one Git repository, `aml-monitoring-system`, with a Maven parent POM (Java 21, Spring Boot 4.1.1 BOM)
and one module per service, plus `common-lib` for the error model, correlation-ID filter and versioned event schemas.
The React app lives in `frontend-react/`. Each service owns its own MySQL schema; there are no cross-schema joins.

## Consequences
- One PR can change a schema in `common-lib` and both producer and consumer, so contract changes stay atomic.
- Services still deploy as separate images, so the runtime stays a real microservice topology.
- The build is slower than a single service build; CI builds the whole reactor.
