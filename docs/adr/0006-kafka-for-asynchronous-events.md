# 0006. Apache Kafka (KRaft mode) as the only message broker

- **Status:** Accepted
- **Date:** 2026-11-29

## Context
An order involves several services (order, payment, restaurant dashboard, delivery, notifications). Calling them all synchronously would couple them tightly and make one slow or failed service block the whole order. Search and AI indexes must also follow changes to restaurants and menus. We considered using both RabbitMQ and Kafka.

## Decision
We will use **Apache Kafka** as the **only** message broker for business events between services, running in **KRaft mode** (no ZooKeeper; Kafka 4 removed ZooKeeper support). Services publish facts ("order.accepted") and interested services react. Events are JSON with `eventId`, `eventType`, `occurredAt`, `version` and a payload, published with the transactional outbox pattern, and consumers are idempotent. High-frequency driver location updates do **not** go through Kafka (see [ADR 0011](0011-redis-geo-and-websocket-tracking.md)).

## Consequences
- Services are decoupled in time: if notification-service is down, events wait and are processed later.
- Events are kept for a retention period, so a new consumer (e.g. search or AI) can rebuild its data by replaying them.
- Eventual consistency: different services see a change at slightly different times; the UI must handle in-progress states.
- One broker technology to learn, run and monitor.

## Alternatives considered
- **RabbitMQ in addition to Kafka:** a good broker, but running two brokers doubles the learning and operations work for no clear benefit at our scale.
- **RabbitMQ only:** simpler routing and lighter, but no event replay, and Kafka is more frequently requested for event-driven backends.
- **Synchronous REST calls only:** simplest, but tight coupling and cascading failures.
