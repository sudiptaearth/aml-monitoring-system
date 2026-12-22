# ADR 0005: Pin Spring Cloud 2025.1.x for Spring Boot 4.1.1

- Status: Accepted (2026-12-21)

## Context
The plan flagged a mismatched Gateway or Feign version as the most likely early blocker. Spring Cloud 2025.1.x
(from 2025.1.2) supports Boot 4.1; 2026.0 targets Boot 4.2.

## Decision
The parent POM imports the Spring Cloud 2025.1.6 BOM alongside Spring Boot 4.1.1. Gateway, Eureka, OpenFeign and
Resilience4j versions all come from that BOM; modules never pin them individually.

## Consequences
- Moving to Boot 4.2 means moving to the 2026.0 train in the same change.
