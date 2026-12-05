# 0011. Redis GEO for driver positions and WebSocket (STOMP) for live tracking

- **Status:** Accepted
- **Date:** 2026-11-29

## Context
Dispatch must find the nearest available drivers to a restaurant within milliseconds (SRS NFR-PERF-04), while drivers send a new location about every 10 seconds (FR-DLV-02). Customers must see the driver move on a map within about 3 seconds of each update (NFR-PERF-03). Only the latest position matters for dispatch; older positions are not needed for it.

## Decision
- delivery-service stores each **online, available** driver's latest position in **Redis GEO** (`GEOADD`) and finds the nearest drivers with `GEOSEARCH ... BYRADIUS ... ASC`. Entries expire when a driver stops sending updates.
- Customers receive live positions over **WebSocket using STOMP**, subscribing to `/topic/orders/{orderId}/tracking`; the subscription is authorised so only that order's customer receives it (BR-11). The gateway proxies the WebSocket connection.
- Location updates are **not** published to Kafka; business events (assigned, picked up, delivered) are.
- With several delivery-service replicas, a broker relay (Redis pub/sub or a STOMP broker) shares messages between replicas (Phase 8).

## Consequences
- Fast nearest-driver queries without heavy database load.
- Live positions are temporary by design; anything needed for history or audit is stored separately and pruned after 30 days (NFR-PRV-02).
- WebSocket connections are long-lived, which affects load balancing and scaling; we test this in the load tests (NFR-SCA-01).

## Alternatives considered
- **PostgreSQL + PostGIS:** powerful geographic queries, but writing every 10-second update to a relational database is heavier than needed for "latest position only".
- **Elasticsearch geo queries:** good for searching restaurants, not for rapidly changing driver positions.
- **Client polling every few seconds:** simpler, but more requests and slower updates than server push.
- **Server-Sent Events (SSE):** simpler one-way push; WebSocket/STOMP chosen because drivers may also send updates over the same channel later.
