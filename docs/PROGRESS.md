# FoodSphere — Project Progress & Roadmap

> A living document: what has been built, why, and what comes next.
> Update the task, the status table and the [Update log](#update-log) in the same pull request as the work.

**Last updated:** 2026-12-30

---

## Contents

1. [Project overview](#1-project-overview)
2. [Status at a glance](#2-status-at-a-glance) — includes [Team & ownership](#team--ownership)
3. [Lessons carried over from ShopSphere](#3-lessons-carried-over-from-shopsphere)
4. [Roadmap (Phases 0–8)](#4-roadmap-phases-08)
5. [Concepts learned](#5-concepts-learned)
6. [Command cheat sheet](#6-command-cheat-sheet)
7. [Update log](#update-log)

---

## 1. Project overview

**FoodSphere** is an **AI-powered** food delivery platform for Sri Lanka: customers order from nearby restaurants, restaurants manage menus and orders, and drivers deliver while customers track them live. Requirements are in the [SRS](SRS.md), structure in [architecture.md](architecture.md), decisions in the [ADRs](adr/README.md).

**What makes it different** ([ADR 0012](adr/0012-ai-first-platform.md)): six core AI features, built from Phase 3 on:

| # | AI feature | SRS | Phase | Owner |
|---|---|---|---|---|
| 1 | AI ordering assistant (plain language and Singlish → proposed cart) | FR-AI-07, 08 | 6 | 👤 Ridmal |
| 2 | Menu digitiser (photo of a paper menu → draft menu) | FR-AI-09 | 3 | 👤 Dilumi |
| 3 | Smart food tags + food profile | FR-AI-10, 11 | 3 (tags), 6 (profile) | 👤 Dilumi |
| 4 | Smart ETA (machine learning, rain and rush hour) | FR-AI-05 | 7 | 👤 Ridmal |
| 5 | Review insights (sentiment, summaries, top complaints) | FR-AI-04 | 7 | 👥 Both |
| 6 | Smart recommendations (history, profile, time, weather) | FR-AI-03 | 7 | 👤 Dilumi |

Supporting: help chatbot (FR-AI-01, 👤 Dilumi), semantic search (FR-AI-02, FR-SRC-06, 👤 Ridmal), simulator for training data (FR-AI-12, 👤 Ridmal), AI usage and evaluation dashboard (FR-AI-13, 👥 Both).

| Service | Port | Store |
|---|---:|---|
| discovery-service (Eureka) | 8761 | — |
| api-gateway | 8080 | — |
| user-service | 8081 | PostgreSQL `users_db` |
| restaurant-service | 8082 | MongoDB |
| cart-service | 8083 | Redis |
| order-service | 8084 | PostgreSQL `orders_db` |
| payment-service | 8085 | PostgreSQL `payments_db` |
| search-service | 8086 | Elasticsearch |
| notification-service | 8087 | PostgreSQL `notifications_db` |
| delivery-service | 8088 | PostgreSQL `deliveries_db` + Redis GEO |
| review-service | 8089 | PostgreSQL `reviews_db` |
| ai-service (FastAPI) | 8090 | PostgreSQL `ai_db` + pgvector |
| frontend (Next.js) | 3000 | — |

---

## 2. Status at a glance

| Phase | Scope | Status |
|---|---|---|
| **0** | Documents, repository, workflow | ✅ Done |
| **1** | Foundation: Maven, Eureka, gateway, service skeletons, Docker Compose, database per service, CI | ✅ Done |
| **2** | Accounts: four roles, JWT, refresh tokens, approvals | ⬜ |
| **3** | Restaurants, menus, location search, cart; 🤖 AI foundation, menu digitiser, food tags, semantic search | ⬜ |
| **4** | Orders + payments: Saga, PayHere, cash on delivery, refunds | ⬜ |
| **5** | ⭐ Delivery: driver location, nearest-driver dispatch, live tracking; 🤖 delivery simulator | ⬜ |
| **6** | Frontend: customer app, restaurant dashboard, driver app, admin; 🤖 AI ordering assistant, food profile | ⬜ |
| **7** | Reviews, notifications; 🤖 smart ETA, review insights, recommendations, help chatbot | ⬜ |
| **8** | Production: observability, resilience, Kubernetes, cloud, load tests | ⬜ |

### Team & ownership

| Name | GitHub | Role |
|---|---|---|
| Dilumi | Dilumi26 | Co-developer, repository owner |
| Ridmal | RidmalChamod | Co-developer |

Every task is tagged **👤 Ridmal**, **👤 Dilumi** or **👥 Both** (pair-programmed).

**How we split the work.** FoodSphere is a learning project: by the end, each of us should be able to build every part of a full-stack, AI-powered system. Rules:

1. **By service, not by layer:** each person owns services end to end (entity → API → tests → Docker → docs), and both of us do backend *and* frontend.
2. **The other person reviews every pull request, and runs it locally**, not just reads it: reviewing is how we learn the parts we didn't build.
3. **Swap areas:** whoever led an area in ShopSphere or an earlier phase does something different next.
4. **Pair-program the hard shared parts:** gateway JWT, event formats, the AI foundation (LLM client, fake LLM, evaluation runner), the order Saga, dispatch ↔ Saga, k6 load tests.
5. **The builder writes the docs** for their feature and demos and explains it at the weekly sync.
6. **Both of us build AI:** each builds at least one LLM feature, one agent or tool-calling feature, one embeddings feature and one machine-learning model ([ADR 0012](adr/0012-ai-first-platform.md)).
7. **Each of us builds every technology at least once** with our own hands (see the coverage table below). Reviewing does not count.
8. **One owner per service.** The owner's first pull request sets up the service: structure, configuration, main entity, database connection. The other person then adds their features inside it, in their own package.
9. **Agree interfaces before coding:** entity fields, event formats and API paths are written down and agreed in the owner's first pull request.
10. **Don't wait:** while an owner's first pull request is open, the other person builds the parts that don't depend on it (business logic and unit tests).
11. **Workload check at the end of each phase:** if one of us carried more, the next phase is rebalanced and this file updated.

**Service owners**

| 👤 Ridmal owns | 👤 Dilumi owns |
|---|---|
| restaurant-service, cart-service, order-service, delivery-service, review-service | user-service, search-service, payment-service, notification-service, ai-service (and discovery-service, api-gateway from Phase 1) |

**Work per phase** (details and requirement IDs in [section 4](#4-roadmap-phases-08))

| Phase | Ridmal | Dilumi | Both |
|---|---|---|---|
| 0 Documents | Add starter documents | Create repo, branch protection, project board | Review SRS, answer open questions → v0.2 |
| 1 Foundation | Maven parent + wrapper, Docker Compose + infrastructure, CI | Discovery + gateway, service skeletons, Postgres init (database per service) | First full run |
| 2 Accounts | JWT service, register, login (access token), restaurant/driver applications + approval, JaCoCo in CI | Entities + Flyway, refresh tokens + sign-out, password reset, roles, profile, addresses, error handler, suspend, account deletion | Gateway JWT validation, rate limiting |
| 3 Shopping | restaurant-service (MongoDB: restaurants, hours) + events, cart-service (Redis), keyword search (Elasticsearch); 🤖 semantic search | Menus (MongoDB), images, search-service (indexing, geo, filters), demo data; 🤖 menu digitiser, food tags | `restaurant-events` format; 🤖 LLM provider ADR, AI foundation |
| 4 Orders | order-service state machine, checkout re-check, cash on delivery + refunds | payment-service (PayHere, signature checks, idempotency, earnings) | Saga, outbox, timeouts |
| 5 Delivery ⭐ | delivery-service: driver location (Redis GEO), customer live tracking (WebSocket), location history deletion; 🤖 simulator | Nearest-driver dispatch, offer push to drivers (WebSocket), fee, formula ETA | Status updates, dispatch ↔ Saga, k6 |
| 6 Frontend | Customer browse → checkout, driver app; 🤖 AI ordering assistant | Customer tracking + history, restaurant dashboard, frontend Dockerfile; 🤖 food profile | Next.js setup, auth pages, admin panel, end-to-end test, accessibility |
| 7 Extras | review-service; 🤖 smart ETA model | notification-service; 🤖 recommendations, help chatbot | 🤖 review insights, AI dashboard; event catalogue |
| 8 Production | Prometheus + Grafana, Kubernetes cluster, cloud, HTTPS, secrets | Tracing + logs, CI image pipeline, Helm charts, backups | Resilience, k6, runbook |

**Coverage check: every technology is built by both of us**

| Technology | Ridmal builds | Dilumi builds |
|---|---|---|
| Docker, CI | Phase 1, JaCoCo (2) | Frontend Dockerfile (6), image pipeline (8) |
| Spring Security, JWT | Access tokens (2) | Refresh tokens, reset (2) |
| PostgreSQL, JPA, Flyway | Applications (2), orders (4) | Users (2), payments (4) |
| MongoDB | Restaurants (3) | Menus (3) |
| Redis | Cart, driver positions (3, 5) | Dispatch queries (5) |
| Elasticsearch | Keyword search (3) | Indexing, geo search (3) |
| Kafka, Saga | Restaurant events, Saga (3, 4) | Indexing consumer, Saga (3, 4) |
| State machine, business rules | Orders (4) | Dispatch offers (5) |
| Payments, webhooks, idempotency | Cash on delivery, refunds (4) | PayHere, signature checks (4) |
| WebSocket | Customer tracking (5) | Driver offers (5) |
| Next.js | Checkout, driver app (6) | Tracking, restaurant dashboard (6) |
| LLM features | Ordering assistant (6) | Menu digitiser, food tags (3) |
| Agents, tool calling | Ordering assistant (6) | Help chatbot with tools (7) |
| Embeddings | Semantic search (3) | Recommendations (7) |
| Machine learning | Smart ETA (7) | Recommendations (7) |
| Observability | Metrics, Grafana (8) | Tracing, logs (8) |
| Kubernetes | Cluster, deployment (8) | Helm charts (8) |

---

## 3. Lessons carried over from ShopSphere

Problems we already solved once; the fixes are built into the plan.

| Lesson | What we do in FoodSphere |
|---|---|
| Docker builds copying only one module `pom.xml` fail ("child module does not exist") | Each Dockerfile copies the root `pom.xml` **and every module's `pom.xml`** |
| A Spring Boot jar without the `repackage` goal is not runnable | Bind `repackage` in the parent's `pluginManagement` |
| Child poms need `<relativePath>../../pom.xml</relativePath>` | Set it in every module from the start |
| Tests that need a real database fail in CI | A `test` profile (H2 or Testcontainers); Eureka disabled in tests |
| `mvnw` loses its executable bit when committed from Windows → CI exit code 126 | CI runs `chmod +x mvnw` before building |
| Windows line endings break shell scripts in containers | `.gitattributes` forces LF (`* text=auto eol=lf`) — already in this repo |
| Eleven parallel Maven builds downloading the same libraries → "Remote host terminated the handshake" | BuildKit cache mount `--mount=type=cache,id=maven-repo,target=/root/.m2,sharing=locked` |
| Image pulls fail with "short read … unexpected EOF" on a slow connection | `docker compose pull --ignore-buildable` in a retry loop, then `up -d` |
| Postgres init scripts run **only on an empty volume** | Init script in place before the first start; volume reset documented in CONTRIBUTING |
| C: drive full → Docker's disk turned read-only ("input/output error") | Docker Desktop disk image on a drive with free space (Settings → Resources → Advanced) |
| `mvnw.cmd` "fail to move MAVEN_HOME" on Windows (antivirus) | Rerun, or copy Maven into `~/.m2/wrapper/dists/...` (see CONTRIBUTING) |
| Kafka with ZooKeeper had to be migrated later | Kafka in **KRaft mode** from day one |
| Spring Boot 3.3 went out of support during the project | Start on the current major version (Spring Boot 4, Java 25) |

**Met in FoodSphere Phase 1:**

| Problem | Fix |
|---|---|
| Spring Cloud Gateway 5 renamed its starter; the old one no longer works | Use `spring-cloud-starter-gateway-server-webflux`; routes live under `spring.cloud.gateway.server.webflux` |
| Spring Boot 4 renamed things: `spring-boot-starter-web` and the `HealthEndpoint` package | Use `spring-boot-starter-webmvc`; import `HealthEndpoint` from `org.springframework.boot.health.actuate.endpoint` |
| The Temurin JRE images have no `curl` or `wget`, so the Docker healthcheck could not run | The runtime stage of `services/Dockerfile` installs `curl` |
| Kafka's healthcheck timed out while eleven services started at once | Kafka healthcheck timeout raised to 15 s |
| A PostgreSQL installed on Windows already held port 5432, so the container could not start | Every host port is a variable in `.env` (`POSTGRES_PORT=5433`); containers still use `postgres:5432` |
| The gateway returned 503 for a few seconds after start-up | Normal: its copy of the Eureka list refreshes about every 30 s. Wait, then retry |
| A 7.6 GB laptop could not run the stack with the default memory limits | `SPRING_MEM_LIMIT=384m` in `.env`; the full stack uses about 4 GB |

All of these are also in CONTRIBUTING "Common problems" where they affect setup.

---

## 4. Roadmap (Phases 0–8)

Each task lists *done when* (acceptance criteria). Requirement IDs refer to the [SRS](SRS.md).

### Phase 0 — Documents and workflow ✅

- [x] **0.1 Create the repository** — 👤 Dilumi
  - Create an **empty** public repo `foodsphere` (no README, licence or .gitignore, so the first push does not conflict); invite RidmalChamod as collaborator.
  - *Done when:* both of us can push.
- [x] **0.2 Add the starter documents** — 👤 Ridmal
  - Commit this documentation set as the first commit: `Add project documentation (Phase 0)`.
- [x] **0.3 Protect `main`** — 👤 Dilumi (repository owner)
  - Settings → Branches → rule for `main`: require a pull request with 1 approval; require status checks (once CI exists in 1.7).
- [x] **0.4 Project board** — 👤 Dilumi
  - GitHub Projects board (To do / In progress / Review / Done); one issue per task, assigned to its owner.
- [x] **0.5 Review the SRS and answer open questions Q1–Q11** — 👥 Both
  - *Done when:* SRS v0.2 merged.
- **Documents (Phase 0):**
  - [x] SRS v0.1 — [SRS.md](SRS.md)
  - [x] Architecture (C4 context + containers, Saga, dispatch, tracking) — [architecture.md](architecture.md)
  - [x] ADRs 0001–0011 — [adr/](adr/README.md)
  - [x] Roadmap with ownership — this file
  - [x] CONTRIBUTING, ONBOARDING, PR and issue templates, LICENSE (MIT)
  - [x] SRS v0.2 (open questions answered)

### Phase 1 — Foundation ✅

Rebuild the foundation ourselves, using ShopSphere as a reference, so we both understand every file.

- [x] **1.1 Install tools** — 👥 Both: JDK 25 (Temurin), Docker Desktop (memory and disk location set), IDE, Node 22 LTS, Python 3.12+. *Done when:* everyone's `java -version` shows 25.
- [x] **1.2 Maven parent + wrapper** — 👤 Ridmal: root `pom.xml` (Java 25, Spring Boot 4 and Spring Cloud BOMs, compiler `-parameters`, `repackage`), Maven wrapper. *Done when:* `./mvnw verify` succeeds.
- [x] **1.3 Discovery + gateway** — 👤 Dilumi: Eureka server; gateway with explicit `lb://` routes for every service. *Done when:* the Eureka dashboard runs and the gateway starts.
- [x] **1.4 Service skeletons** — 👤 Dilumi: user, restaurant, cart, order, payment, search, notification, delivery, review (Spring Boot app class, `application.yml` with `${ENV:default}`, Actuator health, Eureka client, test profile); ai-service FastAPI skeleton with `/health`.
- [x] **1.5 Docker Compose + infrastructure** — 👤 Ridmal: multi-stage Dockerfiles with locked cache mounts; Compose with anchors, healthchecks, `depends_on: service_healthy`; PostgreSQL (pgvector), MongoDB, Redis, Elasticsearch, Kafka (KRaft), Zipkin, Mailpit; `.env.example`.
- [x] **1.6 Database per service** — 👤 Dilumi: Postgres init script creating `users_db`, `orders_db`, `payments_db`, `deliveries_db`, `reviews_db`, `notifications_db`, `ai_db` (+ pgvector), each with its own login and `CONNECT` revoked from others. *Done when:* each login reaches only its own database (test the refusal too).
- [x] **1.7 CI** — 👤 Ridmal: GitHub Actions — JDK 25, `chmod +x mvnw`, `./mvnw -B -ntp verify`, `docker compose config --quiet`; badge in README; required checks added to branch protection.
- [x] **1.8 First full run** — 👥 Both: `docker compose up -d`; all containers healthy; services in Eureka; a request through the gateway reaches a service.
- *Done when:* the full stack runs on **both** laptops and CI is green.
- **Documents (Phase 1):**
  - [x] README run instructions — [README](../README.md#run-it-locally)
  - [x] Command cheat sheet — [§6](#6-command-cheat-sheet)
  - [x] Lessons learned — [§3](#3-lessons-carried-over-from-shopsphere), plus new entries in CONTRIBUTING "Common problems"

### Phase 2 — Accounts ⬜

user-service owner: 👤 Dilumi.

- [x] **Agree the interfaces** (data model, API paths, token contents, error format, open questions) — [agreements/phase-2-accounts.md](agreements/phase-2-accounts.md) — 👥 Both
- [x] **First:** `User`, `Role`, `Address`, `DriverProfile` entities; **Flyway** migrations — 👤 Dilumi
- [x] JWT service: create and check access tokens (user id, role, 15-minute expiry, secret from the environment) with unit tests; can start before the entities (NFR-SEC-02, 06) — 👤 Ridmal
- [x] Register customer, BCrypt, duplicate checks (FR-USR-01, 04, 05) — 👤 Ridmal
- [x] Login → access token (FR-USR-06) — 👤 Ridmal
- [x] First admin account created at start-up from `.env` (FR-USR-08) — 👤 Ridmal
- [ ] Refresh tokens (stored hashed, replaced on each refresh), sign-out revokes them (FR-USR-06, 07; NFR-SEC-02) — 👤 Dilumi (issuing started in #34: `RefreshTokenService.issue`, `hash`; add rotation, reuse detection and sign-out)
- [ ] Password reset by email link (FR-USR-11) — 👤 Dilumi
- [x] Restaurant-owner and driver applications; admin approves or rejects with a reason (FR-USR-02, 03, FR-ADM-01) — 👤 Ridmal
- [ ] Role-based access (FR-USR-08); profile and addresses (FR-USR-09, 10) — 👤 Dilumi (part 1 done in #38: Spring Security, role checks, `403 ACCOUNT_PENDING`; profile and addresses follow)
- [x] Global error handler with the API-03 error format — 👤 Dilumi (started by Ridmal in #33; Spring Security's 401/403 follow in #38)
- [ ] Admin suspends and reactivates accounts (FR-USR-13); account deletion (NFR-PRV-03) — 👤 Dilumi
- [ ] JWT validation at the gateway; rate-limited sign-in (NFR-SEC-04) — 👥 Both (token check done in #41; the sign-in limit follows)
- [x] JaCoCo coverage report and 70% check on business logic in CI (NFR-MNT-02) — 👤 Ridmal
- [ ] Unit, MockMvc and Testcontainers tests; OpenAPI docs; ownership checks (NFR-SEC-03) — each owner for their code, in every service from now on
- [ ] *(Could)* Google sign-in (FR-USR-12) — 👤 Ridmal
- **Documents (Phase 2):** data model (users, roles, driver profiles) — `docs/data-model.md` 👤 Dilumi · test strategy — `docs/testing.md` 👤 Dilumi · security notes — `docs/security.md` 👤 Ridmal · ADR: JWT and refresh tokens ✅ [ADR 0013](adr/0013-jwt-and-refresh-tokens.md) 👤 Ridmal
- *Done when:* each role can register, sign in and call a protected endpoint through the gateway; refresh, sign-out and password reset work; approvals work; CI green with the coverage check.

### Phase 3 — Restaurants, menus, search, cart ⬜

Owners: restaurant-service and cart-service 👤 Ridmal; search-service and ai-service 👤 Dilumi.

- [ ] **First:** restaurant-service: restaurant profile, pending approval, hours, delivery radius, minimum order, open now; only approved, open restaurants are orderable (FR-RST-01…03, 08, 09) — 👤 Ridmal
- [ ] Publish `restaurant-events` (FR-RST-10) — 👤 Ridmal · event format agreed first — 👥 Both
- [ ] Menus inside restaurant-service: categories, items, options and add-ons, available / sold out (FR-RST-04…07) — 👤 Dilumi
- [ ] Image upload (FR-RST-01, 05) + ADR on image storage — 👤 Dilumi
- [ ] cart-service: single-restaurant cart, options, guest merge, expiry (FR-CRT-01…04) — 👤 Ridmal
- [ ] **First:** search-service: index from `restaurant-events`; restaurants delivering to a location; filters; delivery time and fee on results (FR-SRC-01, 02, 04) — 👤 Dilumi
- [ ] Keyword search with typo tolerance; *(Could)* autocomplete (FR-SRC-03, 05) inside search-service — 👤 Ridmal
- [ ] Demo data for Kandy and Colombo: restaurants, menus, drivers (SRS Q4) — 👤 Dilumi
- **🤖 AI (Phase 3)**
  - [ ] **First:** ADR on the LLM provider and models (SRS Q7) — 👥 Both
  - [ ] AI foundation in ai-service: one LLM client module (provider behind configuration), usage and cost logging per feature, daily cost cap and per-user rate limit (NFR-AI-03), fake LLM for tests and CI (NFR-AI-02), evaluation runner (NFR-AI-01) — 👥 Both
  - [ ] Menu digitiser: upload a menu photo or PDF → background job → draft menu with uncertain items highlighted; the owner confirms and restaurant-service publishes; photo deleted afterwards (FR-AI-09, BR-16) + evaluation set of 30 menus — 👤 Dilumi
  - [ ] Smart food tags from `restaurant-events`: suggestions sent back to restaurant-service as "AI-suggested" until the owner confirms; allergy notice (FR-AI-10, BR-16, BR-17) + evaluation set — 👤 Dilumi
  - [ ] Menu embeddings in pgvector and semantic dish search (FR-AI-02, FR-SRC-06) + evaluation set — 👤 Ridmal
- **Documents (Phase 3):** data model (restaurants, menus, cart keys) · event catalogue started — `docs/events.md` · **AI design note** — `docs/ai.md` (prompts, evaluation targets, cost limits, safety rules, preventing invented answers) 👥 Both
- *Done when:* an approved restaurant publishes a menu, possibly created from a photo; dishes carry confirmed food tags; a customer finds it by location, by keyword or by meaning, and builds a cart. CI uses the fake LLM.

### Phase 4 — Orders and payments ⬜

Owners: order-service 👤 Ridmal; payment-service 👤 Dilumi.

- [ ] **First:** order-service: placement and validation (BR-02), price snapshot (BR-07), state machine (SRS §8.3), restaurant accept/reject with timeout (BR-03), preparing / ready, cancellation (BR-04), history for customers and restaurants (FR-ORD-01…09) — 👤 Ridmal
- [ ] Re-check availability and prices at checkout (FR-CRT-05) — 👤 Ridmal
- [ ] **First:** payment-service: PayHere sandbox, notification signature verification, idempotency (FR-PAY-01, 03, 04; NFR-SEC-07) — 👤 Dilumi
- [ ] Cash on delivery and refunds inside payment-service (FR-PAY-02, 05) — 👤 Ridmal
- [ ] Commission, restaurant and driver earnings (FR-PAY-06, BR-10) — 👤 Dilumi
- [ ] Saga orchestration, transactional outbox, idempotent consumers, persisted timeouts (NFR-REL-01, 02) — 👥 Both
- [ ] *(Could)* reorder (FR-ORD-10) — 👤 Ridmal
- **Documents (Phase 4):** Saga design — `docs/saga.md` 👥 Both · event catalogue (order, payment) · threat model for payment notifications 👤 Dilumi · ADRs: Saga style, outbox 👥 Both
- *Done when:* paid and cash orders reach ACCEPTED; rejection and timeout refund correctly; a duplicated payment notification changes nothing; price changes are shown before payment.

### Phase 5 — Delivery and live tracking ⭐ ⬜

delivery-service owner: 👤 Ridmal.

- [ ] **First:** driver online/offline and location updates into Redis GEO (FR-DLV-01, 02) — 👤 Ridmal
- [ ] Customer live tracking over WebSocket/STOMP with per-order authorisation (FR-DLV-06, BR-11, NFR-PRV-01) — 👤 Ridmal
- [ ] Delete precise location history after 30 days (NFR-PRV-02) — 👤 Ridmal
- [ ] Nearest-driver dispatch with offers, 30 s timeout, widening radius, failure path (FR-DLV-03, 04, 10; BR-06) — 👤 Dilumi
- [ ] Offer push to drivers over WebSocket (FR-NOT-03) — 👤 Dilumi
- [ ] Delivery fee and ETA by formula (FR-DLV-07, 08); *(Could)* delivery code (FR-DLV-09) — 👤 Dilumi
- [ ] Delivery status updates (FR-DLV-05) — 👥 Both
- [ ] 🤖 Delivery and order simulator: realistic deliveries and orders for Kandy and Colombo (distance, preparation time, rain, rush hours, driver supply), marked as simulated (FR-AI-12) — 👤 Ridmal
- [ ] Integrate dispatch with the order Saga; k6 test of dispatch and tracking (NFR-PERF-03/04) — 👥 Both
- **Documents (Phase 5):** dispatch design (algorithm, timeouts, failure cases) — `docs/dispatch.md` 👤 Dilumi · ADR: map and distance provider 👤 Ridmal
- *Done when:* an accepted order gets the nearest driver, the customer watches the driver move, and delivery completes the order.

### Phase 6 — Frontend ⬜

- [ ] Next.js setup (TypeScript, Tailwind, component library), LKR formatting, translatable strings (NFR-LOC-01, 02) — 👥 Both
- [ ] Frontend production Dockerfile — 👤 Dilumi
- [ ] Customer app: location, restaurant list and map, menu, cart, checkout — 👤 Ridmal
- [ ] Customer app: live tracking, order history — 👤 Dilumi
- [ ] Driver app (mobile-first, NFR-USE-02): online toggle, offer countdown, status buttons, earnings — 👤 Ridmal
- [ ] Restaurant dashboard: incoming orders with sound alert (FR-NOT-02), menu editor with the menu digitiser and tag review, hours, earnings summary (FR-PAY-07) — 👤 Dilumi
- [ ] Auth pages; admin panel: approvals, search (FR-ADM-02), fee settings (FR-ADM-03), disputes and refunds (FR-ADM-04), metrics (FR-ADM-05). Each service owner adds the admin endpoints for their service — 👥 Both
- [ ] 🤖 **AI ordering assistant:** an agent in ai-service that calls the search, menu and cart APIs as the signed-in customer, uses the food profile, asks when unclear, proposes a cart with reasons; streamed chat UI in the customer app; never orders or pays (FR-AI-07, 08; BR-14, 15; NFR-AI-04, 08) + evaluation set including Singlish and prompt-injection cases — 👤 Ridmal
- [ ] 🤖 **Food profile:** `FoodProfile` in user-service, settings screen, and search and menus hide or mark conflicting dishes (FR-AI-11) — 👤 Dilumi
- [ ] Frontend unit tests for your own pages; one Playwright end-to-end test of the full order — 👥 Both
- [ ] Accessibility check of customer pages (NFR-ACC-01) — 👥 Both
- **Documents (Phase 6):** wireframes and page flows · user guide · CHANGELOG v0.1 (MVP) · README screenshots
- *Done when:* the full order → dispatch → tracking → delivery flow works in the browser for all four roles, and a customer can order through the AI assistant (UC-05) with normal search as the fallback.

### Phase 7 — Reviews, notifications, AI ⬜

Owners: review-service 👤 Ridmal; notification-service 👤 Dilumi.

- [ ] review-service (FR-REV-01…05) — 👤 Ridmal
- [ ] notification-service: email templates, web push, sent from Kafka events (FR-NOT-01, 04, 05) — 👤 Dilumi
- **🤖 AI (Phase 7)**
  - [ ] **Smart ETA:** train on simulated deliveries with weather; show a time range and the reason for delays; replaces the formula only if its MAE is lower (FR-AI-05, BR-18, NFR-AI-06) + ADR on the ETA model and weather data — 👤 Ridmal
  - [ ] **Smart recommendations:** from history, food profile, time of day and weather, with reasons and an off switch (FR-AI-03, BR-18) — 👤 Dilumi
  - [ ] **Review insights:** sentiment per review, summary for customers, weekly top complaints for owners (FR-AI-04) — 👥 Both (Ridmal: review events and screens; Dilumi: ai-service)
  - [ ] **Help chatbot:** RAG over FoodSphere's policies, citing sources, with tools for "where is my order?" and refund status (FR-AI-01) — 👤 Dilumi
  - [ ] AI usage, cost and evaluation dashboard in the admin panel (FR-AI-13) — 👥 Both
  - [ ] *(Could)* demand forecast (FR-AI-06), fake-order risk score (FR-AI-14), voice ordering (FR-AI-15) — unassigned
- **Documents (Phase 7):** model card for the ETA and recommendation models (data, features, scores, limits; simulated data stated) · AI evaluation report · event catalogue completed · CHANGELOG v1.0
- *Done when:* the six core AI features work end to end, each meets its evaluation target, and switching the AI off (cost cap or ai-service stopped) leaves ordering working.

### Phase 8 — Production ⬜

- [ ] Metrics (Micrometer → Prometheus) and Grafana dashboards (NFR-OBS-01) — 👤 Ridmal
- [ ] Tracing in Zipkin across services and events; structured JSON logs, centralised (NFR-OBS-02, 03) — 👤 Dilumi
- [ ] CI builds and pushes images; Helm charts (NFR-DEP-02) — 👤 Dilumi
- [ ] Kubernetes cluster, cloud deployment, HTTPS, secrets from a secret store (NFR-SEC-01, 06); live demo link — 👤 Ridmal
- [ ] Database backup and restore — 👤 Dilumi
- [ ] Resilience: timeouts, retries, circuit breakers, graceful degradation (NFR-AVL-01, NFR-AI-05) — 👥 Both
- [ ] k6 load tests against NFR-SCA-01; results in README — 👥 Both
- **Documents (Phase 8):** deployment guide 👤 Ridmal · monitoring guide 👤 Dilumi · runbook (Kafka, database, payment, dispatch, AI provider failures) 👥 Both · privacy policy and terms · SECURITY.md

**Kept up to date in every phase:** README, this file (with each task), SRS (when requirements change), new ADRs (whenever a significant decision is made).

---

## 5. Concepts learned

Add a row whenever one of us learns something worth remembering (concepts already learned in ShopSphere are listed in its PROGRESS.md).

| Concept | One-line meaning | Where in FoodSphere |
|---|---|---|
| Redis GEO | Store points and find the nearest ones quickly | delivery-service dispatch |
| WebSocket / STOMP | A connection that stays open so the server can push updates | Live tracking |
| KRaft | Kafka's built-in metadata mode; no ZooKeeper | docker-compose.yml |
| Load-balancer cache | The gateway keeps a copy of the Eureka list and refreshes it about every 30 s, so a service that has just started can get a 503 for a few seconds | api-gateway |
| Host port vs container port | `127.0.0.1:5433:5432` publishes the container's 5432 on 5433 on your machine; containers still use `postgres:5432` | docker-compose.yml, `.env` |

---

## 6. Command cheat sheet

| Command | Purpose |
|---|---|
| `./mvnw clean verify` (Windows: `.\mvnw.cmd clean verify`) | Build and test all Java services |
| `./mvnw -pl services/user-service spring-boot:run` | Run one service from the terminal |
| `docker compose up -d --build` | Build changed images, then start everything in the background |
| `docker compose up -d --build user-service` | Rebuild and restart one service after changing its code |
| `docker compose stop user-service` | Stop one container (e.g. to run that service from the IDE) |
| `docker compose ps` | Status and health |
| `docker compose logs -f delivery-service` | Follow one service's logs |
| `docker compose down` | Stop (keeps data) |
| `docker compose down -v` | Stop and **delete data** |
| `docker compose pull --ignore-buildable` | Download the infrastructure images only (repeat if a slow connection breaks it) |
| `docker compose exec postgres psql -U postgres` | Open a SQL prompt in the Postgres container |
| `docker compose cp infrastructure/postgres/test-isolation.sh postgres:/tmp/` then `docker compose exec postgres bash /tmp/test-isolation.sh` | Check that each service's login reaches only its own database |
| `docker stats --no-stream` | Memory and CPU used by each container |

---

## Update log

| Date | Change |
|---|---|
| 2026-11-29 | Project started. Phase 0 documents: SRS v0.1, architecture, ADRs 0001–0011, roadmap with ownership, contributing and onboarding guides, templates, MIT licence. |
| 2026-12-09 | Ticked 0.1 (repository created, both can push) and 0.2 (Phase 0 documents committed in `fec618e`). |
| 2026-12-10 | Phase 0 complete: `main` protected (PR + 1 approval, admins included, no force pushes); project board with issues #3–#13 for Phase 0–1 tasks; SRS v0.2 merged (#2). Fixed the SRS contents link to section 10. |
| 2026-12-14 | 1.2 done: Maven parent POM (Spring Boot 4.2.0, Spring Cloud 2026.0.0, Java 25 enforced) and Maven wrapper merged (#15). |
| 2026-12-16 | 1.6 done: Postgres init script creates one database and one login per service, revokes `CONNECT` from `PUBLIC`, enables pgvector in `ai_db`; `infrastructure/postgres/test-isolation.sh` passes all 49 login/database checks plus pgvector, and fails when isolation is broken on purpose. |
| 2026-12-16 | 1.3 done: discovery-service (Eureka, 8761) and api-gateway (8080) with explicit `lb://` routes for every service, a WebSocket route to delivery-service and a URL route to ai-service. Gateway uses `spring-cloud-starter-gateway-server-webflux` (Spring Cloud Gateway 5 renamed the old starter; routes live under `spring.cloud.gateway.server.webflux`). Verified: dashboard runs, gateway registers as UP, `/api/v1/users/me` returns 503 until user-service exists. |
| 2026-12-16 | 1.5 part 1: `docker-compose.yml` with PostgreSQL + pgvector, MongoDB, Redis, Elasticsearch, Kafka (KRaft), Zipkin and Mailpit, each with a healthcheck, named volumes and ports bound to 127.0.0.1; `.env.example` (#16). Service Dockerfiles follow once the skeletons (1.4) exist. Board automation: pushing a `<type>/<issue>-<name>` branch moves the issue to In Progress (#17). |
| 2026-12-16 | 1.7 CI: GitHub Actions runs `./mvnw -B -ntp verify` on JDK 25 and validates `docker-compose.yml` on every PR and push to `main`; badge in README. 1.7 gets ticked once both checks are required in branch protection. |
| 2026-12-16 | 1.4 done: skeletons for user, restaurant, cart, order, payment (#21), search, notification, delivery and review services (web MVC, Actuator health, Eureka client, `${ENV:default}` config, test profile without Eureka, a test that each starts and reports UP), plus the ai-service FastAPI skeleton with `/health` and a pytest test. No data stores yet: each is added in its phase. Spring Boot 4 renames met: `spring-boot-starter-webmvc` (was `-web`), `HealthEndpoint` now in `org.springframework.boot.health.actuate.endpoint`. Verified: `/api/v1/users/me` through the gateway now returns 404 from user-service (route reaches the service). |
| 2026-12-16 | 1.7 done: `Build and test (Maven)` and `Validate Docker Compose` are required status checks on `main` (branches need not be up to date, so a merge into `main` does not force every open PR to re-merge and lose its approval). |
| 2026-12-16 | 1.5 done: one multi-stage `services/Dockerfile` for all eleven Spring services (build argument `SERVICE`; copies every module's `pom.xml`; shared `maven-repo` cache mount with `sharing=locked`; JRE runtime as a non-root user, heap = 75% of the container limit) and `ai-service/Dockerfile` (Python 3.12 slim, venv). Compose runs all 12 with anchors (`x-spring-service`, `x-spring-env`), Actuator healthchecks and `depends_on: discovery-service: service_healthy`. The Temurin images have no curl or wget, so the runtime stage installs curl for the healthcheck. Kafka's healthcheck timeout raised to 15s: it starts a JVM and timed out while eleven services started at once. Verified: all 19 containers healthy, ten services registered in Eureka, `/api/v1/users/me` through the gateway reaches user-service. |
| 2026-12-16 | 1.1 done: both laptops have JDK 25 (`java -version` shows 25), Docker Desktop with its disk image on D:, Node 22 and Python 3.12+ (results on #6). Ridmal's `~/.m2` moved to D: (C: low on space). Dilumi's WSL memory (5 GB) to be raised before the first full run (1.8). |
| 2026-12-17 | 1.8 done, Phase 1 complete: the full stack runs on both laptops (Ridmal: #24; Dilumi: 7.6 GB laptop, Docker 5.8 GB, `SPRING_MEM_LIMIT=384m`). All 19 containers healthy; 10 services UP in Eureka; every gateway route returns the service's own 404 (ai-service too); database isolation test passes inside Compose. Measured memory: about 4.0 GB in total (Spring services about 200 MB each, Elasticsearch 0.8 GB, Kafka 0.45 GB). Met: a PostgreSQL installed on Windows held port 5432, so the container could not start: set `POSTGRES_PORT=5433` in `.env`. Right after start-up the gateway returned 503 for a few seconds until its copy of the Eureka list refreshed. |
| 2026-12-18 | Phase 1 documents done: README "Run it locally" section (commands, URLs to check, the 503 right after start-up) and Phase 1 status; Phase 1 problems added to §3 (Gateway 5 and Spring Boot 4 renames, no curl in Temurin images, Kafka healthcheck timeout, port 5432 in use, low memory); four new entries in CONTRIBUTING "Common problems"; cheat sheet extended (image pull, psql, database isolation test, `docker stats`). |
| 2026-12-18 | AI-first scope ([ADR 0012](adr/0012-ai-first-platform.md), SRS v0.3): six core AI features (ordering assistant, menu digitiser, food tags and profile, smart ETA, review insights, recommendations), AI rules BR-14 to BR-18 and AI quality, cost and safety requirements NFR-AI-01 to 08. AI moved earlier: AI foundation, digitiser, tags and semantic search in Phase 3; simulator in Phase 5; assistant and food profile in Phase 6; ETA, insights, recommendations and chatbot in Phase 7. Rule 6 added: both of us build AI. Semantic search moved from Dilumi to Ridmal. |
| 2026-12-18 | New work split so both of us learn the whole full-stack system: rules 7–11 in §2 (each of us builds every technology, one owner per service, interfaces agreed first, no waiting, workload check per phase); service owners (Ridmal: restaurant, cart, order, delivery, review; Dilumi: user, search, payment, notification, ai); Phase 2–8 tasks re-assigned; coverage table. Requirements that had no task now have owners (FR-USR-11, 13; FR-CRT-05; FR-PAY-07; FR-ADM-02…05; NFR-PRV-02, 03; NFR-MNT-02; NFR-ACC-01; NFR-LOC-01, 02; demo data; frontend tests; backups). Food profile (FR-AI-11) moved to Phase 6, Dilumi, to keep Phase 3 balanced. |
| 2026-12-21 | Phase 2 started: interfaces agreed in [agreements/phase-2-accounts.md](agreements/phase-2-accounts.md): `users`, `addresses`, `driver_profiles`, `applications`, `refresh_tokens` and `password_reset_tokens` tables; auth, user and admin endpoints with owners; access token (HS256, 15 minutes, claims `sub`, `role`, `status`, no personal data); API-03 error codes. Decisions: one role per account; refresh token in the response body until Phase 6, 7-day lifetime, rotated with reuse detection; shared security module from Phase 3; Phase 2 approves owner accounts, Phase 3 approves restaurants; sign-in limited to 5 attempts per minute per IP and per email; no `user-events` until Phase 5. |
| 2026-12-21 | Phase 2 issues #29–#43 created on the board, one per task, with owners. [ADR 0013](adr/0013-jwt-and-refresh-tokens.md) accepted (#31): HS256 access tokens from `JWT_SECRET`, 15 minutes, checked at the gateway and in each service; Spring Security's Nimbus JWT support for signing and checking; opaque refresh tokens stored as SHA-256 hashes, 7 days, rotated with reuse detection. RS256 recorded as the upgrade if a third party must verify tokens. |
| 2026-12-22 | user-service connected to `users_db` (#30): Flyway `V1` creates the six tables from agreement §3, with check constraints and partial unique indexes (one default address, one pending application per user); JPA entities, five enums and repositories in the agreed packages; tests use Testcontainers PostgreSQL (`pgvector/pgvector:pg17`), so Docker must be running for `mvnw verify`; Compose passes the database settings and waits for PostgreSQL. Agreement §3 updated: `phone` and `password_hash` may be empty only for deleted accounts (#28, point 3). |
| 2026-12-23 | JWT service in user-service (#32): `JwtService` creates HS256 access tokens with exactly the agreed claims (`iss`, `sub`, `role`, `status`, `iat`, `exp`, `jti`), 15 minutes, and checks them with 30 s clock skew; rejects a wrong signature, changed payload, `alg: none`, expiry, wrong issuer, malformed tokens and missing or unknown claims, all with one message. Start-up fails if `JWT_SECRET` is missing or under 32 bytes. Uses only `spring-security-oauth2-jose`, so no login wall yet. `JWT_SECRET` added to `.env.example` and Compose: **add it to your own `.env`**. |
| 2026-12-23 | Register customer (#33): `POST /api/v1/auth/register` returns `201` with the user summary (never the hash). Email trimmed and lower-cased, phone stored as `+94…` (`PhoneNumbers`), password stored as a BCrypt hash (cost 10, `spring-security-crypto` only). Duplicate email or phone gives `409 EMAIL_TAKEN` / `PHONE_TAKEN`, also when two sign-ups race (the unique-constraint error is mapped by name). Input rules give `400 VALIDATION_FAILED` with one entry per field; `@MaxUtf8Bytes(72)` stops passwords BCrypt cannot take. Started the shared error handler in `common` (`ApiError`, `ApiException`, `GlobalExceptionHandler`) for #39 to complete. 45 new tests (unit, MockMvc, Testcontainers). |
| 2026-12-24 | Login (#34): `POST /api/v1/auth/login` returns `200` with the agreed token response (15-minute access token, refresh token, `user` part) and `Cache-Control: no-store`. Wrong email, wrong password and deleted accounts all give the same `401 INVALID_CREDENTIALS`, and every attempt runs exactly one BCrypt check (a dummy hash when there is no account), so timing reveals nothing (measured through the gateway: about 0.33 s for both). `SUSPENDED` gives `403 ACCOUNT_SUSPENDED`, only after the password matched; `PENDING_APPROVAL` and `REJECTED` sign in with their status in the token. Added `RefreshTokenService` in `token`: 48 random bytes (64 characters), only the SHA-256 hash stored, a new family per sign-in, 7 days (`foodsphere.refresh-token.ttl`); #35 adds rotation and sign-out. 34 new tests. |
| 2026-12-25 | Error handler completed (#39): every error from user-service now has the agreed shape (`status`, `error`, `message`, `path`, `timestamp`, `details`). New exceptions in `common` (`NotFoundException`, `ConflictException`, `ForbiddenException` → `ACCESS_DENIED`, `AccountPendingException`, `UnauthenticatedException`) and in `token` (`InvalidRefreshTokenException`, `InvalidResetTokenException` → `INVALID_TOKEN`). A wrong type in the URL → `400 VALIDATION_FAILED` naming the field; optimistic-locking clash → `409 CONFLICT`; Spring's own web errors keep their status (unknown URL → `404 NOT_FOUND`, `405 METHOD_NOT_ALLOWED`, `415 UNSUPPORTED_MEDIA_TYPE`); anything else → `500 INTERNAL_ERROR`, logged, with nothing from the exception in the response. The `Clock` bean moved from `jwt` to `common/ClockConfig`. Not here: Spring Security's 401/403 (with #38), `429 RATE_LIMITED` (gateway, #41), `LICENCE_PLATE_TAKEN` (with #37). |
| 2026-12-28 | First admin (#45): `AdminAccountInitializer` (an `ApplicationRunner`, so it runs after Flyway) creates an `ADMIN`/`ACTIVE` account named "Admin" from `ADMIN_EMAIL`, `ADMIN_PASSWORD` and `ADMIN_PHONE` when no admin exists, and never touches an existing one. The values are checked by building a `RegisterRequest` and running the same validator as sign-up, so the rules can never drift apart; email lower-cased, phone stored as `+94…`, BCrypt hash. All three empty: a warning, no admin (tests, CI). Half set, a broken rule, or an email/phone already used: start-up stops with a message naming the variable, never its value. The password is never logged. Added `UserRepository.existsByRole`. **Add the three `ADMIN_*` lines from `.env.example` to your own `.env`** to get a local admin. 16 new tests. |
| 2026-12-29 | Test coverage in CI (#42): JaCoCo 0.8.16, configured in the root `pom.xml` and switched on in user-service. `./mvnw verify` fails when the tests run less than 70% of the lines of the service, or of any single `*Service` class (NFR-MNT-02); start-up, configuration and DTO classes are not counted. user-service is at 78%. CI uploads the HTML report as `coverage-report`. Skeleton services add the plugin with their first real logic. How to open the report and what to do when the check fails: CONTRIBUTING §7. |
| 2026-12-29 | Owner and driver applications, part 1 (#37): `POST /api/v1/auth/register/restaurant-owner` and `/register/driver` create a `PENDING_APPROVAL` account, a `PENDING` application and, for drivers, the vehicle, in one transaction. Plates are stored in one form (`LicencePlates`: `wp cab 1234` → `WP CAB-1234`). Duplicates give `409 LICENCE_PLATE_TAKEN` or the new `LICENCE_NUMBER_TAKEN`, also in a race, and leave no account behind. Migration `V2`: plate and licence number may be empty for bicycles only. `ApplicationReviewService` approves or rejects application and account together; already reviewed, or two admins at once → `409 CONFLICT`. The password rules moved into one annotation, `@ValidPassword`, for the password reset (#36) to reuse. **Part 2 (list, approve and reject endpoints) needs #38 first**, so nobody can approve through the API yet. |
| 2026-12-29 | Token check at the gateway (#41, part 1): every path needs a valid access token except `/api/v1/auth/**` (sign-out does need one) and `/actuator/health`. Missing, expired, changed or wrongly signed tokens all give the same `401 UNAUTHENTICATED` in the agreed format and never reach a service. A bad token on a public path is ignored, so an app with an expired token can still refresh. `Authorization` is passed on unchanged; `X-User-*` headers from clients are removed. **The gateway now needs `JWT_SECRET` too** (Compose passes it from `.env`; for the IDE, add it to the run settings), and calling any other address on port 8080 without a token gives 401. JaCoCo check switched on for api-gateway. Part 2: 5 sign-in or registration attempts per minute, in Redis. |
| 2026-12-30 | Security in user-service, part 1 (#38): Spring Security checks the access token on every request with `JwtService.verify`, so a request that reaches the service without passing the gateway still needs a token. Same public list as the gateway (`/api/v1/auth/**` except sign-out, health check); everything else needs an `ACTIVE` account, except sign-out and `GET /users/me`, which pending and rejected accounts may also use. Roles on the endpoint with `@PreAuthorize("hasRole('ADMIN')")`; the caller comes from `@AuthenticationPrincipal CurrentUser`, taken only from the token. Refusals in the agreed format: `401 UNAUTHENTICATED`, `403 ACCESS_DENIED`, `ACCOUNT_PENDING` (pending, rejected) or `ACCOUNT_SUSPENDED`, also when `@PreAuthorize` refuses inside a controller (the #58 note). An invalid token on a public path is ignored, so an expired token never blocks `/auth/refresh`. No CSRF, no session, no default password user. 29 new tests. |
| 2026-12-30 | Admin endpoints for applications, part 2 (#37): `GET /api/v1/users/applications` (filters `status` and `type`, pages of 20, at most 100, oldest first), `POST .../{id}/approve` and `.../{id}/reject` with a reason. `ADMIN` only, with `@PreAuthorize` on the whole controller; the reviewing admin comes from the token. Each application is returned with its applicant and, for drivers, the vehicle. Sorting is limited to `submittedAt` and `reviewedAt`; another field gives `400`. An approved user gets the `ACTIVE` status with their next sign-in or refresh. |
