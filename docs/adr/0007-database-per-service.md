# 0007. Database per service, with the store chosen per service

- **Status:** Accepted
- **Date:** 2026-11-29

## Context
If services share one database, they become coupled through the schema: one service's table change can break another, and services cannot be deployed or scaled independently. FoodSphere's data also has different shapes: relational orders and payments, flexible restaurant and menu documents, short-lived carts, fast-changing driver positions, search indexes and vector embeddings.

## Decision
Each service **owns its data** and is the only one that reads or writes it. Others get data through the owner's API or through events.

| Service | Store |
|---|---|
| user, order, payment, delivery, review, notification | PostgreSQL — one database and one login per service |
| restaurant | MongoDB (restaurants and nested menus) |
| cart | Redis (expiring keys) |
| delivery (live positions) | Redis GEO (latest position only) |
| search | Elasticsearch (geo + full-text, derived from events) |
| ai | PostgreSQL + pgvector (embeddings, derived) |

Locally, one PostgreSQL container (`pgvector/pgvector` image) hosts all PostgreSQL databases. An init script creates each database owned by its own login and revokes `CONNECT` from everyone else, so a service physically cannot open another service's database. In production each database can move to its own server by changing only the connection URL.

## Consequences
- Services evolve independently; schema changes stay inside one service.
- The right store for each data shape.
- No cross-service joins or transactions: data is combined in APIs or copied via events, and multi-service writes use Sagas.
- More stores to run, back up and learn.

## Alternatives considered
- **One shared database:** simplest, allows joins, but couples all services and undermines [ADR 0003](0003-microservices-architecture.md).
- **PostgreSQL for everything** (JSONB, PostGIS instead of Redis GEO): fewer technologies and a reasonable real-world choice; rejected to use each store for its strength and gain experience with them.
