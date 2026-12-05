# FoodSphere — Architecture

This document describes how FoodSphere is structured, using the [C4 model](https://c4model.com) (zoom levels: context → containers → components). Requirements are in the [SRS](SRS.md); the reasons behind each choice are in the [ADRs](adr/README.md).

> **Status:** planned architecture (Phase 0). Sections are updated as each phase is built.

---

## 1. System context (C4 level 1)

Who uses FoodSphere and which outside systems it depends on.

```mermaid
flowchart TB
    C([Customer])
    R([Restaurant owner])
    D([Driver])
    A([Admin])
    FS[FoodSphere<br/>food delivery platform]
    PH[(PayHere<br/>card payments)]
    MAP[(Map tiles and<br/>geocoding)]
    IMG[(Image storage)]
    EM[(Email provider)]
    PU[(Web push)]
    LLM[(LLM provider)]

    C -- browse, order, pay, track --> FS
    R -- manage menu, accept orders --> FS
    D -- go online, accept and deliver --> FS
    A -- approve, configure, resolve --> FS
    FS -- hosted checkout, refunds --> PH
    PH -- payment notification --> FS
    FS -- maps, address search --> MAP
    FS -- store images --> IMG
    FS -- send email --> EM
    FS -- send push --> PU
    FS -- chatbot, embeddings --> LLM
```

---

## 2. Containers (C4 level 2)

Each box is something that runs on its own (an app, a service or a data store).

```mermaid
flowchart TB
    subgraph Clients
      WEB[Next.js web apps<br/>customer · restaurant · driver · admin]
    end

    GW[API Gateway<br/>Spring Cloud Gateway :8080<br/>routing, JWT check, rate limits, WebSocket proxy]
    EU[Discovery<br/>Eureka :8761]

    subgraph Services
      US[user-service :8081]
      RS[restaurant-service :8082]
      CS[cart-service :8083]
      OS[order-service :8084<br/>Saga orchestrator]
      PS[payment-service :8085]
      SS[search-service :8086]
      NS[notification-service :8087]
      DS[delivery-service :8088<br/>dispatch + live tracking]
      VS[review-service :8089]
      AI[ai-service :8090<br/>Python FastAPI]
    end

    K{{Kafka<br/>KRaft mode}}

    PG[(PostgreSQL + pgvector<br/>one database per service)]
    MG[(MongoDB)]
    RD[(Redis<br/>carts · GEO driver positions)]
    ES[(Elasticsearch)]

    WEB -- HTTPS REST + WebSocket --> GW
    GW --> US & RS & CS & OS & PS & SS & DS & VS & AI
    GW -. lookup .-> EU
    Services -. register .-> EU

    US --> PG
    OS --> PG
    PS --> PG
    DS --> PG
    VS --> PG
    NS --> PG
    AI --> PG
    RS --> MG
    CS --> RD
    DS --> RD
    SS --> ES

    RS & OS & PS & DS & VS & US -- publish events --> K
    K -- consume --> OS & PS & DS & SS & NS & AI & VS
```

| Container | Technology | Port | Responsibility | Store |
|---|---|---:|---|---|
| Web apps | Next.js, TypeScript, Tailwind | 3000 | Customer app, restaurant dashboard, driver app, admin panel | — |
| api-gateway | Spring Cloud Gateway | 8080 | Single entry point, routing, JWT validation, rate limiting, WebSocket proxy | — |
| discovery-service | Eureka | 8761 | Service registry | — |
| user-service | Spring Boot | 8081 | Accounts, roles, addresses, driver profiles, tokens | PostgreSQL `users_db` |
| restaurant-service | Spring Boot | 8082 | Restaurants, hours, delivery area, menus | MongoDB |
| cart-service | Spring Boot | 8083 | Single-restaurant carts | Redis |
| order-service | Spring Boot | 8084 | Orders, state machine, **Saga orchestration**, timeouts | PostgreSQL `orders_db` |
| payment-service | Spring Boot | 8085 | PayHere, cash on delivery, refunds, earnings | PostgreSQL `payments_db` |
| search-service | Spring Boot | 8086 | Geo + keyword search over restaurants and dishes | Elasticsearch |
| notification-service | Spring Boot | 8087 | Email and push from events | PostgreSQL `notifications_db` |
| **delivery-service** | Spring Boot | 8088 | Driver availability, **nearest-driver dispatch**, offers, **live tracking (WebSocket)**, fees, ETA | PostgreSQL `deliveries_db` + Redis GEO |
| review-service | Spring Boot | 8089 | Restaurant and driver reviews | PostgreSQL `reviews_db` |
| ai-service | Python, FastAPI | 8090 | Help chatbot (RAG), embeddings for semantic search | PostgreSQL `ai_db` + pgvector |
| Kafka | Apache Kafka (KRaft) | 9092 / 29092 | Event backbone between services | — |

---

## 3. Key flows

### 3.1 Request flow (synchronous)

```mermaid
sequenceDiagram
    participant B as Browser
    participant G as API Gateway
    participant E as Eureka
    participant S as restaurant-service
    participant M as MongoDB
    B->>G: GET /api/v1/restaurants/42/menu
    G->>G: route by path (JWT check for protected routes)
    G->>E: where is restaurant-service?
    E-->>G: 172.18.0.9:8082
    G->>S: forward request
    S->>M: find menu
    M-->>S: documents
    S-->>G: 200 OK (JSON)
    G-->>B: 200 OK (JSON)
```

### 3.2 Order Saga (asynchronous)

`order-service` coordinates the order across services through Kafka events (orchestration; to be confirmed by ADR in Phase 4). Each step has a compensating action.

```mermaid
sequenceDiagram
    participant O as order-service
    participant P as payment-service
    participant R as Restaurant dashboard
    participant D as delivery-service
    participant N as notification-service
    O->>O: create order (PENDING_PAYMENT) + outbox event
    O-)P: order.created
    P-)O: payment.completed
    O->>O: PLACED, start 5-min acceptance timer
    O-)R: order.placed (dashboard alert)
    R->>O: accept
    O-)D: order.accepted
    D->>D: find nearest driver, send offers
    D-)O: driver.assigned
    R->>O: ready for pickup
    D-)O: delivery.picked-up / delivery.delivered
    O->>O: DELIVERED
    O-)N: order.delivered (receipt + review prompt)
```

| Failure | Compensation |
|---|---|
| `payment.failed` | Order → PAYMENT_FAILED; cart kept for retry |
| Restaurant rejects or 5-minute timeout | Order → REJECTED; `refund.requested` → payment-service refunds |
| No driver within 10 minutes (`dispatch.failed`) | Admin alerted; order → CANCELLED; refund; restaurant notified |
| Customer cancels before acceptance | Order → CANCELLED; refund |

Every consumer is **idempotent** (it stores processed `eventId`s), and events are written with the **transactional outbox** pattern, so no event is lost or applied twice.

### 3.3 Dispatch and live tracking

```mermaid
sequenceDiagram
    participant Dr as Driver app
    participant G as Gateway
    participant D as delivery-service
    participant RD as Redis GEO
    participant C as Customer app
    loop every ~10 s while online
      Dr->>G: POST /api/v1/drivers/me/location
      G->>D: forward
      D->>RD: GEOADD drivers:available lng lat driverId (TTL 60 s)
    end
    Note over D: order.accepted received
    D->>RD: GEOSEARCH from restaurant, radius 3 km, nearest first
    RD-->>D: [driverA 0.8 km, driverB 1.9 km]
    D-->>Dr: offer (30 s countdown)
    Dr->>D: accept
    D-)D: driver.assigned (Kafka)
    C->>G: WebSocket SUBSCRIBE /topic/orders/{id}/tracking
    loop while delivering
      Dr->>D: location update
      D-->>C: push driver position (STOMP)
    end
```

- **Redis GEO** keeps only the latest position of each online driver and finds the nearest ones quickly ([ADR 0011](adr/0011-redis-geo-and-websocket-tracking.md)).
- Location updates do **not** go through Kafka: they are frequent and only the latest one matters. Business events (assigned, picked up, delivered) do.
- With several delivery-service replicas, WebSocket messages are shared through a broker relay (Redis pub/sub or a STOMP broker) so any replica can push to any customer (Phase 8).

---

## 4. Kafka topics (planned)

| Topic | Producer | Consumers | Example events |
|---|---|---|---|
| `user-events` | user-service | notification, delivery | `user.registered`, `driver.approved` |
| `restaurant-events` | restaurant-service | search, ai, order | `restaurant.approved`, `menu.item.updated`, `menu.item.sold-out` |
| `order-events` | order-service | payment, delivery, notification, review | `order.created`, `order.placed`, `order.accepted`, `order.cancelled`, `order.delivered` |
| `payment-events` | payment-service | order, notification | `payment.completed`, `payment.failed`, `refund.completed` |
| `delivery-events` | delivery-service | order, notification, payment | `driver.assigned`, `delivery.picked-up`, `delivery.delivered`, `dispatch.failed` |
| `review-events` | review-service | restaurant, ai | `review.created` |

Full field definitions go into `docs/events.md` as each topic is implemented.

---

## 5. Cross-cutting concerns

| Concern | Approach | Phase |
|---|---|---|
| Authentication | JWT issued by user-service, validated at the gateway and in services | 2 |
| Authorisation | Roles (CUSTOMER, RESTAURANT_OWNER, DRIVER, ADMIN) + ownership checks | 2 |
| Configuration | `application.yml` with `${ENV:default}`; secrets from `.env` / Kubernetes Secrets | 1 |
| Data consistency | Database per service, Saga with compensation, outbox, idempotent consumers | 4 |
| Timeouts | Persisted deadlines (acceptance, offers) checked by a scheduler, safe across restarts | 4–5 |
| Resilience | Timeouts, retries, circuit breakers (Resilience4j), graceful degradation | 8 |
| Observability | Actuator + Micrometer → Prometheus/Grafana; tracing with Zipkin; JSON logs | 8 |
| API documentation | springdoc-openapi (Swagger UI) per service | 2+ |

---

## 6. Deployment

**Local (Phases 1–7):** one `docker compose up -d` starts all containers on a private Docker network. Containers reach each other by service name (`postgres:5432`, `kafka:9092`); your machine reaches published ports on `localhost`. One PostgreSQL container hosts a separate database and login per service, created by an init script ([ADR 0007](adr/0007-database-per-service.md), [ADR 0009](adr/0009-docker-compose-local-kubernetes-deployment.md)).

**Production (Phase 8):** Kubernetes with Helm charts; GitHub Actions builds and pushes images; managed or in-cluster data stores; HTTPS ingress; live demo link in the README.
