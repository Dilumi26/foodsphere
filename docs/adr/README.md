# Architecture Decision Records (ADRs)

An ADR records one significant decision: the situation, what was decided, and the consequences. ADRs are short, numbered and never deleted. If a decision changes, write a new ADR that **supersedes** the old one and update the old one's status.

## Index

| # | Decision | Status | Date |
|---|---|---|---|
| [0001](0001-record-architecture-decisions.md) | Record architecture decisions as ADRs | Accepted | 2026-11-29 |
| [0002](0002-food-delivery-domain.md) | Build a food delivery platform (FoodSphere) instead of continuing the e-commerce project | Accepted | 2026-11-29 |
| [0003](0003-microservices-architecture.md) | Build FoodSphere as microservices | Accepted | 2026-11-29 |
| [0004](0004-java-25-and-spring-boot-4.md) | Java 25 (LTS) and Spring Boot 4 for backend services | Accepted | 2026-11-29 |
| [0005](0005-eureka-and-spring-cloud-gateway.md) | Eureka for service discovery and Spring Cloud Gateway as the entry point | Accepted | 2026-11-29 |
| [0006](0006-kafka-for-asynchronous-events.md) | Apache Kafka (KRaft mode) as the only message broker | Accepted | 2026-11-29 |
| [0007](0007-database-per-service.md) | Database per service, with the store chosen per service | Accepted | 2026-11-29 |
| [0008](0008-monorepo-with-maven-multi-module.md) | Monorepo with a Maven multi-module build and the Maven wrapper | Accepted | 2026-11-29 |
| [0009](0009-docker-compose-local-kubernetes-deployment.md) | Docker Compose for local development, Kubernetes + Helm for deployment | Accepted | 2026-11-29 |
| [0010](0010-documentation-as-code.md) | Keep documentation as Markdown in the repository | Accepted | 2026-11-29 |
| [0011](0011-redis-geo-and-websocket-tracking.md) | Redis GEO for driver positions and WebSocket (STOMP) for live tracking | Accepted | 2026-11-29 |
| [0012](0012-ai-first-platform.md) | Make FoodSphere an AI-first food delivery platform | Accepted | 2026-12-18 |
| [0013](0013-jwt-and-refresh-tokens.md) | JWT access tokens (HS256, 15 minutes) and rotating refresh tokens | Accepted | 2026-12-21 |

**Planned** (written when the decision is made): image storage (Phase 3) · LLM provider and models (start of Phase 3, SRS Q7) · Saga orchestration vs choreography and the outbox implementation (Phase 4) · map and distance provider (Phase 5, SRS Q5) · ETA model and weather data source (Phase 7).

## Status values

| Status | Meaning |
|---|---|
| Proposed | Under discussion |
| Accepted | Decided and in effect |
| Deprecated | No longer recommended, not yet replaced |
| Superseded by NNNN | Replaced by a newer ADR |

## Template

Copy this into `NNNN-short-title.md`, using the next free number.

```markdown
# NNNN. Title in a few words

- **Status:** Proposed | Accepted | Superseded by NNNN
- **Date:** YYYY-MM-DD

## Context
What situation or problem forces a decision? What constraints apply?

## Decision
What we decided, stated plainly ("We will ...").

## Consequences
What becomes easier, what becomes harder, and what we must now do.

## Alternatives considered
Other options and why they were not chosen.
```
