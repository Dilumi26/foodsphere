# 0003. Build FoodSphere as microservices

- **Status:** Accepted
- **Date:** 2026-11-29

## Context
FoodSphere has clearly separate areas (accounts, restaurants, orders, payments, delivery, search, reviews, notifications, AI) with different load patterns: driver location updates are frequent and small, search is read-heavy, payments must be very reliable. The project's goal is also to learn and demonstrate distributed-systems skills used by companies such as WSO2, 99x and Sysco LABS.

## Decision
We will build FoodSphere as about ten independently deployable services, each owning one business capability and its data, communicating through REST (synchronous) and Kafka events (asynchronous), behind an API gateway. See [architecture.md](../architecture.md).

## Consequences
- Each service can be developed, tested, deployed and scaled on its own (e.g. more delivery-service replicas at lunchtime).
- Both team members can own different services with few merge conflicts.
- We take on distributed-systems complexity: network failures, eventual consistency, Sagas, tracing and more infrastructure. These are deliberate learning goals.
- Local development needs more memory (roughly 6–8 GB for the full stack).

## Alternatives considered
- **Modular monolith:** one deployable with clear modules. Simpler and a sound choice for many real products, but it does not exercise the distributed-systems skills this project targets. Its module boundaries are the same as our service boundaries, so the design thinking carries over.
- **Serverless functions:** less operational work, but strong cloud lock-in and harder to run fully on a laptop.
