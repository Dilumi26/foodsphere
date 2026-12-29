# FoodSphere

[![CI](https://github.com/Dilumi26/foodsphere/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Dilumi26/foodsphere/actions/workflows/ci.yml)

FoodSphere is an AI-assisted **food delivery platform** for Sri Lanka. Customers order from nearby restaurants and track their driver live on a map; restaurants manage menus and incoming orders; drivers receive delivery offers and deliver them; admins approve partners and keep the platform running.

> **Status:** Phase 1 (foundation) done: all twelve service skeletons, the gateway, Eureka and the data stores run together in Docker Compose, and CI builds and tests every pull request. Next: Phase 2, accounts and sign-in. See [docs/PROGRESS.md](docs/PROGRESS.md).

## Highlights

- **Microservices** with Spring Boot 4 and Java 25, behind Spring Cloud Gateway with Eureka discovery
- **Event-driven order Saga** over Kafka, with compensation (refunds), transactional outbox and idempotent consumers
- **Nearest-driver dispatch** with Redis GEO, time-limited offers and widening search radius
- **Live tracking** of drivers over WebSocket (STOMP)
- **Location-based search** of restaurants and dishes with Elasticsearch, plus AI semantic search
- **Payments** with PayHere (sandbox) and cash on delivery, including refunds and earnings
- **AI help chatbot** (RAG) answering from FoodSphere's own policies
- Four roles: customer, restaurant owner, driver, admin
- Docker Compose locally; Kubernetes + Helm, Prometheus, Grafana and Zipkin in production

## Architecture

```mermaid
flowchart LR
    WEB[Next.js web apps] --> GW[API Gateway]
    GW --> SVC[10 microservices]
    SVC <--> K{{Kafka}}
    SVC --> DB[(PostgreSQL · MongoDB · Redis · Elasticsearch)]
```

Details: [docs/architecture.md](docs/architecture.md).

## Services

| Service | Port | Responsibility | Store |
|---|---:|---|---|
| api-gateway | 8080 | Single entry point, routing, JWT, rate limits, WebSocket proxy | — |
| discovery-service | 8761 | Eureka service registry | — |
| user-service | 8081 | Accounts, roles, addresses, driver profiles | PostgreSQL |
| restaurant-service | 8082 | Restaurants, opening hours, delivery area, menus | MongoDB |
| cart-service | 8083 | Single-restaurant carts | Redis |
| order-service | 8084 | Orders, state machine, Saga | PostgreSQL |
| payment-service | 8085 | PayHere, cash on delivery, refunds, earnings | PostgreSQL |
| search-service | 8086 | Geo and keyword search | Elasticsearch |
| notification-service | 8087 | Email and push notifications | PostgreSQL |
| delivery-service | 8088 | Dispatch, live tracking, delivery fee, ETA | PostgreSQL + Redis GEO |
| review-service | 8089 | Restaurant and driver reviews | PostgreSQL |
| ai-service | 8090 | Help chatbot, semantic search (Python, FastAPI) | PostgreSQL + pgvector |
| frontend | 3000 | Customer app, restaurant dashboard, driver app, admin panel (Next.js) | — |

## Run it locally

You need JDK 25 and Docker Desktop. Give Docker at least 6 GB of memory: the whole stack uses about 4 GB.

```bash
git clone https://github.com/Dilumi26/foodsphere.git
cd foodsphere
cp .env.example .env            # Windows: copy .env.example .env
./mvnw clean verify             # Windows: .\mvnw.cmd clean verify
docker compose up -d --build    # the first run builds all 12 service images (several minutes)
docker compose ps               # wait until all 19 containers show (healthy)
```

Then check that it works:

| What | Where |
|---|---|
| Eureka dashboard (ten services listed as UP) | http://localhost:8761 |
| API through the gateway | http://localhost:8080, e.g. `curl http://localhost:8080/api/v1/users/me` (`401 UNAUTHENTICATED` means the gateway works: everything except `/api/v1/auth/**` and the health check needs an access token) |
| Zipkin (tracing) | http://localhost:9411 |
| Mailpit (test email inbox) | http://localhost:8025 |

Right after start-up the gateway can answer 503 for up to about 30 seconds, until it learns from Eureka where the services are. Stop with `docker compose down` (keeps data) or `docker compose down -v` (deletes data).

If a port is already in use, your laptop is short of memory, or a download fails, see **Common problems** in the [contributing guide](CONTRIBUTING.md#1-set-up-your-machine).

## Tech stack

| Area | Technology |
|---|---|
| Backend | Java 25, Spring Boot 4, Spring Cloud (Gateway, Eureka), Spring Security, Spring Data, Maven |
| Messaging | Apache Kafka (KRaft) |
| Data | PostgreSQL + pgvector, MongoDB, Redis (cache + GEO), Elasticsearch |
| Real-time | WebSocket (STOMP) |
| AI | Python, FastAPI, embeddings, retrieval-augmented generation |
| Frontend | Next.js, TypeScript, Tailwind CSS |
| Payments | PayHere (sandbox), cash on delivery |
| DevOps | Docker, Docker Compose, Kubernetes, Helm, GitHub Actions |
| Observability | Prometheus, Grafana, Zipkin |
| Testing | JUnit 5, Mockito, MockMvc, Testcontainers, k6 |

## Repository layout (planned)

```text
foodsphere/
├── pom.xml                 # Maven parent: versions, plugins, module list
├── services/               # Spring Boot services (one folder each)
├── ai-service/             # FastAPI service
├── frontend/               # Next.js apps
├── infrastructure/         # Postgres init scripts, Kubernetes/Helm, monitoring
├── docs/                   # SRS, architecture, ADRs, progress
├── .github/                # CI workflows, PR and issue templates
└── docker-compose.yml
```

## Documentation

| Document | Purpose |
|---|---|
| [Software Requirements Specification](docs/SRS.md) | What the system must do and how well |
| [Architecture](docs/architecture.md) | C4 diagrams, order Saga, dispatch and tracking flows |
| [Architecture Decision Records](docs/adr/README.md) | Why each major choice was made |
| [Progress & roadmap](docs/PROGRESS.md) | Phases, tasks, owners, lessons learned |
| [Contributing guide](CONTRIBUTING.md) | Setup, branches, commits, pull requests, conventions |
| [Onboarding](docs/ONBOARDING.md) | Tools, reading order, first tasks |

## Team

| Name | GitHub |
|---|---|
| Dilumi | [Dilumi26](https://github.com/Dilumi26) |
| Ridmal Chamod | [RidmalChamod](https://github.com/RidmalChamod) |

## License

[MIT](LICENSE)
