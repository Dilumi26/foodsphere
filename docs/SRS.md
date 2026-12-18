# FoodSphere — Software Requirements Specification (SRS)

| | |
|---|---|
| **Version** | 0.3 |
| **Date** | 2026-12-18 |
| **Status** | Baseline for Phase 2 — AI-first scope added: six AI features, AI rules and AI quality requirements ([ADR 0012](adr/0012-ai-first-platform.md)) |
| **Authors** | Ridmal, Dilumi |
| **Related** | [PROGRESS.md](PROGRESS.md) (roadmap), [architecture.md](architecture.md), [ADRs](adr/README.md) |

---

## Contents

1. [Introduction](#1-introduction)
2. [Overall description](#2-overall-description)
3. [Functional requirements](#3-functional-requirements)
4. [Key use cases](#4-key-use-cases)
5. [External interface requirements](#5-external-interface-requirements)
6. [Non-functional requirements](#6-non-functional-requirements)
7. [Data requirements](#7-data-requirements)
8. [Business rules](#8-business-rules)
9. [Release scope](#9-release-scope)
10. [Assumptions and decisions](#10-assumptions-and-decisions)
11. [Traceability](#11-traceability)
12. [Glossary](#12-glossary)

---

## 1. Introduction

### 1.1 Purpose

This document specifies what FoodSphere must do (functional requirements) and how well it must do it (non-functional requirements). It is the reference for design, implementation, testing and scope decisions. Every feature, issue, pull request and test should trace back to a requirement ID here.

### 1.2 Scope

FoodSphere is an **AI-powered**, multi-restaurant **food delivery platform** for Sri Lanka (similar in purpose to PickMe Food or Uber Eats). Customers order from nearby restaurants; restaurants manage menus and incoming orders; drivers accept and deliver orders while customers track them live on a map. The platform handles accounts and roles, restaurants and menus, location-based search, cart, checkout, payments (PayHere and cash on delivery), driver dispatch, live tracking, reviews and notifications.

**What makes FoodSphere different** is that AI is part of the core experience, aimed at Sri Lankan needs ("tell FoodSphere what you want; it handles the rest"):

1. An **AI ordering assistant** that understands requests such as "dinner for 4 under Rs 4,000, one vegetarian, not too spicy", including Singlish, and builds the cart for the customer to confirm.
2. A **menu digitiser** that turns a photo of a paper menu into a draft online menu, so small restaurants can join in minutes.
3. **Smart food tags** (vegetarian, contains beef or pork, seafood, nuts, spice level, …) and a personal **food profile** that filters what each customer sees.
4. A **smart ETA** from a machine-learning model that accounts for rain and rush hour and explains delays.
5. **Review insights**: a summary of what customers say, and the top complaints for owners.
6. **Smart recommendations** based on order history, time of day and weather.

Plus a help chatbot answering from FoodSphere's own policies and semantic dish search. AI suggests; people decide: the AI never sets prices or places an order without the customer's confirmation (section 8, BR-14 to BR-18).

**Out of scope (this version):** native mobile apps (the customer, restaurant and driver apps are responsive web apps), grocery/parcel delivery, table reservations, multi-country operation and currencies, restaurant POS integration, payroll and tax filing for drivers.

### 1.3 Requirement conventions

| Convention | Meaning |
|---|---|
| **ID** | `FR-<MODULE>-<nn>` functional, `NFR-<AREA>-<nn>` non-functional, `BR-<nn>` business rule |
| **Priority** (MoSCoW) | **M** = Must (MVP), **S** = Should, **C** = Could (nice to have), **W** = Won't this version |
| **Phase** | Roadmap phase in [PROGRESS.md](PROGRESS.md) where the requirement is planned |
| "shall" | Mandatory requirement |

### 1.4 References

- ISO/IEC/IEEE 29148:2018 (successor of IEEE 830) — requirements specification structure
- OWASP Top 10 and OWASP ASVS — web security
- PCI DSS — card security (scope minimised by using PayHere hosted checkout)
- Sri Lanka Personal Data Protection Act No. 9 of 2022 — personal and location data
- WCAG 2.1 AA — web accessibility

---

## 2. Overall description

### 2.1 Product perspective

FoodSphere is a new, self-contained system built as microservices behind an API gateway (see [architecture.md](architecture.md)).

```mermaid
flowchart LR
    C[Customer] --> FE[Next.js web apps]
    R[Restaurant owner] --> FE
    D[Driver] --> FE
    A[Admin] --> FE
    FE --> GW[API Gateway]
    FE <-. WebSocket live tracking .-> GW
    GW --> SVC[FoodSphere microservices]
    SVC --> PH[PayHere]
    SVC --> MAP[Map tiles / geocoding]
    SVC --> IMG[Image storage]
    SVC --> EM[Email provider]
    SVC --> PUSH[Web push]
    SVC --> LLM[LLM provider]
    SVC --> WX[Weather data]
    PH -. payment notification .-> GW
```

### 2.2 User classes

| User class | Description | Key needs |
|---|---|---|
| **Guest** | Not signed in | Browse restaurants near a location, view menus, build a cart |
| **Customer** | Registered person ordering food | Order (by browsing or by asking the AI assistant), pay, track the driver live, review, reorder, keep a food profile |
| **Restaurant owner** | Approved restaurant account | Manage restaurant profile, hours and menu (digitised from a photo); accept and prepare orders; see earnings and review insights |
| **Driver** | Approved delivery rider | Go online, receive and accept delivery offers, navigate, update status, see earnings |
| **Admin** | Platform operator | Approve restaurants and drivers, handle disputes and refunds, configure fees, view metrics |
| **System** | Internal services and scheduled jobs | Events, timeouts (restaurant acceptance, driver offers), notifications |

### 2.3 Product functions (summary)

1. Accounts with four roles (customer, restaurant owner, driver, admin) and JWT authentication
2. Restaurant onboarding, opening hours, delivery area and menu management
3. Location-based restaurant discovery and dish search (keyword and AI semantic search)
4. Single-restaurant cart and checkout with a clear price breakdown
5. Payments by card (PayHere) or cash on delivery; refunds
6. Order lifecycle across customer, restaurant and driver
7. **Driver dispatch**: find the nearest available driver and offer the delivery
8. **Live tracking** of the driver on a map
9. Ratings and reviews for restaurants and drivers
10. Email and push notifications
11. **AI features**: ordering assistant, menu digitiser, smart food tags and food profile, smart ETA, review insights, recommendations, help chatbot and semantic dish search
12. Admin approval, moderation, configuration and reporting

### 2.4 Operating environment

| Component | Environment |
|---|---|
| Client | Latest two versions of Chrome, Edge, Firefox, Safari; responsive from 360 px width (driver app is used on phones) |
| Backend | Java 25 / Spring Boot 4 services and a Python FastAPI service, in Docker containers |
| Local development | Docker Compose on Windows 11 (WSL 2), macOS or Linux |
| Deployment | Kubernetes (Helm) on a cloud provider (Phase 8) |

### 2.5 Design and implementation constraints

- Microservices with **database per service**; services never read another service's database ([ADR 0007](adr/0007-database-per-service.md)).
- Asynchronous communication through **Kafka** ([ADR 0006](adr/0006-kafka-for-asynchronous-events.md)).
- All external traffic enters through the **API gateway**; REST APIs are versioned under `/api/v1`.
- Money is stored as decimal amounts in **LKR** (never floating point).
- Card data never touches FoodSphere servers (PayHere hosted checkout).
- Two-person student team: features are prioritised so a working MVP exists before "Could" items.
- All AI and machine learning runs in **ai-service** (Python); Java services call it through its API or events and keep working when it is unavailable ([ADR 0012](adr/0012-ai-first-platform.md)).
- The AI only **suggests**: prices, fees, availability and order state always come from the owning service, and nothing is ordered, paid or published without a person confirming it (BR-14 to BR-16).

### 2.6 Assumptions and dependencies

- PayHere **sandbox** is available for development; no real money is processed.
- Distance for the MVP is straight-line (haversine) distance multiplied by a road factor; real road routing is a later improvement (Q5).
- Drivers use a phone browser that allows location sharing while the driver app is open.
- Demo data (restaurants, menus, drivers) is generated for Kandy and Colombo (Q4).
- A **hosted LLM API** is used; a local model does not fit next to the full stack on the team's laptops (Q7).
- There are no real customers, so the ETA and recommendation models are trained on **simulated** deliveries and orders (FR-AI-12); results are reported as such.

---

## 3. Functional requirements

### 3.1 Accounts and authentication — `user-service`

| ID | Requirement | Priority | Phase |
|---|---|---|---|
| FR-USR-01 | The system shall let a person register as a **customer** with name, email, phone and password. | M | 2 |
| FR-USR-02 | The system shall let a person apply as a **restaurant owner**; the account is limited until an admin approves the restaurant (FR-ADM-01). | M | 2 |
| FR-USR-03 | The system shall let a person apply as a **driver** with vehicle type, licence plate and licence number; the account is limited until an admin approves it. | M | 2 |
| FR-USR-04 | The system shall reject a registration whose email or phone is already used. | M | 2 |
| FR-USR-05 | The system shall store passwords only as strong one-way hashes (BCrypt). | M | 2 |
| FR-USR-06 | The system shall sign users in with email and password and return a short-lived **access token (JWT)** and a **refresh token**. | M | 2 |
| FR-USR-07 | The system shall issue a new access token from a valid refresh token, and revoke refresh tokens on sign-out. | M | 2 |
| FR-USR-08 | The system shall enforce role-based access (CUSTOMER, RESTAURANT_OWNER, DRIVER, ADMIN) on every protected endpoint. | M | 2 |
| FR-USR-09 | A customer shall manage saved delivery addresses, each with a map location (latitude/longitude). | M | 2 |
| FR-USR-10 | A user shall view and update their profile (`GET/PUT /api/v1/users/me`). | M | 2 |
| FR-USR-11 | The system shall let users reset a forgotten password by email link. | S | 2 |
| FR-USR-12 | Customers shall be able to sign in with Google (OAuth2). | C | 2 |
| FR-USR-13 | An admin shall be able to suspend and reactivate any account. | S | 2 |

### 3.2 Restaurants and menus — `restaurant-service`

| ID | Requirement | Priority | Phase |
|---|---|---|---|
| FR-RST-01 | A restaurant owner shall create a restaurant profile: name, description, cuisine types, address and map location, phone, logo and cover image. New restaurants start as **pending approval**. | M | 3 |
| FR-RST-02 | The owner shall set weekly **opening hours** and mark the restaurant temporarily closed. | M | 3 |
| FR-RST-03 | The owner shall set a **delivery radius** (km), **minimum order** amount and average **preparation time**. | M | 3 |
| FR-RST-04 | The owner shall organise the menu into **categories** (e.g. Rice, Kottu, Drinks). | M | 3 |
| FR-RST-05 | The owner shall add, edit and remove **menu items** with name, description, price, image, dietary tags (vegetarian, spicy, …). Tags may be suggested by AI (FR-AI-10); a menu may be started from a photo (FR-AI-09). | M | 3 |
| FR-RST-06 | The owner shall mark a menu item **available / sold out** instantly. | M | 3 |
| FR-RST-07 | Menu items shall support **options and add-ons** with extra prices (e.g. size, extra cheese). | S | 3 |
| FR-RST-08 | Anyone shall view a restaurant's public profile and menu, showing whether it is open now. | M | 3 |
| FR-RST-09 | Only approved, open restaurants shall be orderable. | M | 3 |
| FR-RST-10 | Restaurant and menu changes shall be published as events so search and AI indexes stay current. | M | 3 |

### 3.3 Discovery and search — `search-service`, `ai-service`

| ID | Requirement | Priority | Phase |
|---|---|---|---|
| FR-SRC-01 | The system shall list restaurants that **deliver to the customer's location**, sorted by distance by default. | M | 3 |
| FR-SRC-02 | Results shall be filterable by cuisine, rating, open now, price level and delivery fee. | M | 3 |
| FR-SRC-03 | The system shall support keyword search over restaurants and dishes with typo tolerance. | M | 3 |
| FR-SRC-04 | Each result shall show estimated delivery time and delivery fee for the customer's location. | S | 3 |
| FR-SRC-05 | The system shall offer autocomplete suggestions while typing. | C | 3 |
| FR-SRC-06 | The system shall support **semantic dish search** in natural language (e.g. "something spicy and filling under 1000 rupees"). | S | 3 |

### 3.4 Cart — `cart-service`

| ID | Requirement | Priority | Phase |
|---|---|---|---|
| FR-CRT-01 | Guests and customers shall add, update and remove menu items (with options) in a cart. | M | 3 |
| FR-CRT-02 | A cart shall contain items from **one restaurant only** (BR-01); adding from another restaurant asks to clear the cart. | M | 3 |
| FR-CRT-03 | A guest cart shall merge into the customer's cart after sign-in. | S | 3 |
| FR-CRT-04 | Carts shall expire after a period of inactivity (BR-13). | M | 3 |
| FR-CRT-05 | At checkout the system shall re-check item availability and prices and show any changes before payment. | M | 4 |

### 3.5 Orders — `order-service`

| ID | Requirement | Priority | Phase |
|---|---|---|---|
| FR-ORD-01 | A customer shall place an order from the cart with a delivery address, payment method and optional note for the restaurant. | M | 4 |
| FR-ORD-02 | The system shall validate that the restaurant is open, the address is inside the delivery radius and the minimum order is met (BR-02). | M | 4 |
| FR-ORD-03 | The order shall show a **price breakdown**: items subtotal, delivery fee, service fee, discount and total, saved at order time (BR-07). | M | 4 |
| FR-ORD-04 | The order shall follow the state machine in [section 8.3](#83-order-states); every change is recorded with a timestamp. | M | 4 |
| FR-ORD-05 | The restaurant shall **accept or reject** a new order; with no response in time the order is auto-rejected and refunded (BR-03). | M | 4 |
| FR-ORD-06 | The restaurant shall mark an accepted order **preparing** and **ready for pickup**. | M | 4 |
| FR-ORD-07 | The customer shall cancel an order free of charge until the restaurant accepts it (BR-04). | M | 4 |
| FR-ORD-08 | Customers shall see their order history and the details of each order. | M | 4 |
| FR-ORD-09 | Restaurant owners shall see incoming, active and past orders for their restaurant. | M | 4 |
| FR-ORD-10 | A customer shall **reorder** a past order in one step (items re-checked). | C | 4 |
| FR-ORD-11 | Customers shall schedule an order for a later time. | W | — |

### 3.6 Payments — `payment-service`

| ID | Requirement | Priority | Phase |
|---|---|---|---|
| FR-PAY-01 | The system shall accept card payments through **PayHere hosted checkout** (sandbox). | M | 4 |
| FR-PAY-02 | The system shall support **cash on delivery**, marked paid when the driver confirms collection (BR-08). | M | 4 |
| FR-PAY-03 | Payment notifications from PayHere shall be verified (signature/hash) before they change any state. | M | 4 |
| FR-PAY-04 | Processing shall be **idempotent**: a repeated notification or request never charges or confirms twice. | M | 4 |
| FR-PAY-05 | The system shall issue full refunds for rejected or cancelled paid orders, and partial refunds by admin. | M | 4 |
| FR-PAY-06 | The system shall calculate platform commission, restaurant earnings and driver earnings for every delivered order (BR-10). | S | 4 |
| FR-PAY-07 | Restaurants and drivers shall see an earnings summary per day and week. | S | 6 |
| FR-PAY-08 | Customers shall top up and pay with an in-app wallet. | C | — |

### 3.7 Delivery and live tracking — `delivery-service`

| ID | Requirement | Priority | Phase |
|---|---|---|---|
| FR-DLV-01 | An approved driver shall go **online / offline**. | M | 5 |
| FR-DLV-02 | While online, the driver app shall send the driver's location about every 10 seconds; the system keeps only the latest position for dispatch. | M | 5 |
| FR-DLV-03 | When an order is accepted by the restaurant, the system shall **find the nearest available driver** to the restaurant. | M | 5 |
| FR-DLV-04 | The system shall **offer** the delivery to one driver at a time; if declined or not answered in time, offer it to the next nearest, widening the search radius (BR-06). | M | 5 |
| FR-DLV-05 | The driver shall update delivery status: arrived at restaurant, picked up, delivered. | M | 5 |
| FR-DLV-06 | The customer shall see the driver's position **live on a map** from assignment until delivery, via WebSocket. | M | 5 |
| FR-DLV-07 | The system shall calculate the **delivery fee** from distance (BR-05) and show it before checkout. | M | 5 |
| FR-DLV-08 | The system shall show an **estimated delivery time** (preparation + driver travel) and update it as the order progresses. Phase 5 uses a formula; the smart ETA model (FR-AI-05) replaces it when it is more accurate. | S | 5 |
| FR-DLV-09 | Delivery shall be confirmed by a 4-digit **code** the customer gives the driver. | C | 5 |
| FR-DLV-10 | If no driver is found within the dispatch limit, the system shall alert admin and the customer, and cancel and refund if still unassigned (BR-06). | M | 5 |
| FR-DLV-11 | A **surge multiplier** shall raise the delivery fee during peak demand. | C | — |

### 3.8 Reviews — `review-service`

| ID | Requirement | Priority | Phase |
|---|---|---|---|
| FR-REV-01 | After delivery, a customer shall rate the **restaurant** and the **driver** (1–5 stars) with an optional comment (BR-09). | M | 7 |
| FR-REV-02 | Only customers with a delivered order may review it, once per target per order. | M | 7 |
| FR-REV-03 | Restaurant and driver pages shall show the average rating and review count. | M | 7 |
| FR-REV-04 | Restaurant owners shall reply publicly to reviews. | S | 7 |
| FR-REV-05 | Users shall report inappropriate reviews for admin moderation. | C | 7 |

### 3.9 Notifications — `notification-service`

| ID | Requirement | Priority | Phase |
|---|---|---|---|
| FR-NOT-01 | Customers shall receive an email for order placed, accepted, rejected, delivered (with receipt) and refunded. | M | 7 |
| FR-NOT-02 | Restaurants shall be alerted immediately to new orders in the restaurant dashboard (sound + visual). | M | 6 |
| FR-NOT-03 | Drivers shall be alerted to delivery offers in the driver app. | M | 5 |
| FR-NOT-04 | Customers shall receive browser push notifications for key order updates. | S | 7 |
| FR-NOT-05 | Notifications shall use templates and be sent asynchronously from Kafka events. | M | 7 |
| FR-NOT-06 | SMS notifications for order updates. | C | — |

### 3.10 AI features — `ai-service`

AI is FoodSphere's main difference from other delivery apps (section 1.2). Every AI feature follows the AI rules BR-14 to BR-18 and the AI quality requirements in [section 6.9](#69-ai-quality-cost-and-safety). IDs FR-AI-01 to 06 keep their numbers from v0.2; their priority and phase changed in v0.3.

**The six core AI features**

| ID | Requirement | Priority | Phase |
|---|---|---|---|
| FR-AI-07 | **AI ordering assistant:** a customer shall describe what they want in plain language, in English or Singlish (Sinhala or Tamil written in English letters), with constraints such as number of people, budget, diet, spice level and delivery time (e.g. "dinner for 4 under Rs 4,000, one vegetarian, not too spicy, here by 8"). The assistant shall find suitable restaurants and dishes using the search, menu and cart APIs, explain its choice, and **propose a cart** that the customer can change before checkout. | S | 6 |
| FR-AI-08 | The assistant shall ask a follow-up question when a request is unclear, and say so when nothing fits (e.g. no restaurant open, budget too low) instead of inventing an answer. | S | 6 |
| FR-AI-09 | **Menu digitiser:** a restaurant owner shall upload a photo or PDF of a paper menu; the system shall extract a **draft menu** (categories, items, descriptions, LKR prices, options where visible) that the owner reviews, corrects and publishes. Items the AI is unsure about shall be highlighted. | S | 3 |
| FR-AI-10 | **Smart food tags:** the system shall suggest tags for every menu item from its name and description: vegetarian, vegan, contains beef, contains pork, contains seafood, contains egg, contains dairy, contains nuts, contains alcohol, and spice level 0–3. Suggested tags are shown as "AI-suggested" until the owner confirms or corrects them. | S | 3 |
| FR-AI-11 | **Food profile:** a customer shall save food preferences (e.g. vegetarian, no beef, no pork, nut allergy, mild only). Search results, menus, the assistant and recommendations shall hide or clearly mark items that conflict with the profile. | S | 6 |
| FR-AI-05 | **Smart ETA:** delivery time shall be predicted by a machine-learning model using distance, restaurant preparation history, time of day, day of week, weather (rain) and driver availability. It shall show a time range and, when longer than usual, the main reason (e.g. "slower than usual because of rain"). | S | 7 |
| FR-AI-04 | **Review insights:** the system shall detect the sentiment of each review (positive / negative / mixed), show customers a short summary of what reviewers praise and complain about for each restaurant, and show owners their top complaints and praises per week. | S | 7 |
| FR-AI-03 | **Smart recommendations:** the system shall recommend restaurants and dishes based on the customer's order history, food profile, time of day and weather (e.g. "rainy evening: hot soup and kottu near you"), and say why each one is recommended. | S | 7 |

**Supporting AI features**

| ID | Requirement | Priority | Phase |
|---|---|---|---|
| FR-AI-01 | A **help chatbot** shall answer questions about orders, fees, refunds and policies using FoodSphere's own documents (RAG), citing sources and refusing to invent answers. | S | 7 |
| FR-AI-02 | The service shall create **embeddings** of menu items for semantic search (FR-SRC-06) and recommendations (FR-AI-03). | S | 3 |
| FR-AI-12 | A **delivery and order simulator** shall generate realistic deliveries and orders for Kandy and Colombo (distances, preparation times, rain, rush hours, driver supply) to train and test the ETA and recommendation models. Simulated data shall be marked as simulated. | S | 5 |
| FR-AI-13 | Admins shall see AI usage and cost per day and per feature, and the results of the latest AI evaluation (NFR-AI-01). | S | 7 |

**Could, if time allows**

| ID | Requirement | Priority | Phase |
|---|---|---|---|
| FR-AI-06 | **Demand forecast** for restaurants: expected orders per dish for the coming evening, to help with preparation. | C | — |
| FR-AI-14 | **Fake-order risk score** for cash-on-delivery orders (e.g. new account, very large order, far address), shown to the restaurant and admin. | C | — |
| FR-AI-15 | **Voice ordering:** the customer speaks to the ordering assistant instead of typing. | C | — |

### 3.11 Administration — admin panel across services

| ID | Requirement | Priority | Phase |
|---|---|---|---|
| FR-ADM-01 | An admin shall approve or reject restaurant and driver applications, with a reason. | M | 2–3 |
| FR-ADM-02 | An admin shall view and search users, restaurants, drivers and orders. | M | 6 |
| FR-ADM-03 | An admin shall configure fees: base delivery fee, per-km rate, service fee and commission. | S | 6 |
| FR-ADM-04 | An admin shall handle disputes and issue refunds. | S | 6 |
| FR-ADM-05 | An admin dashboard shall show orders per hour, active drivers, average delivery time and revenue (AI usage and cost: FR-AI-13). | S | 6 |

---

## 4. Key use cases

### UC-01 Customer orders food (happy path)

1. Customer sets a delivery location; the system lists restaurants that deliver there (FR-SRC-01).
2. Customer opens a restaurant, adds items to the cart (FR-CRT-01) and checks out (FR-ORD-01).
3. The system validates the order (FR-ORD-02), calculates the total (FR-ORD-03) and takes payment (FR-PAY-01) or records cash on delivery.
4. The restaurant accepts the order (FR-ORD-05) and starts preparing.
5. The system dispatches the nearest driver (FR-DLV-03/04); the customer sees the driver live (FR-DLV-06).
6. The driver picks up and delivers (FR-DLV-05); the customer gets a receipt (FR-NOT-01) and a review prompt (FR-REV-01).

```mermaid
sequenceDiagram
    actor C as Customer
    participant O as order-service
    participant P as payment-service
    actor R as Restaurant
    participant D as delivery-service
    actor Dr as Driver
    C->>O: Place order
    O->>P: Request payment
    P-->>O: Payment completed
    O->>R: New order
    R-->>O: Accept
    O->>D: Find a driver
    D->>Dr: Offer delivery
    Dr-->>D: Accept
    D-->>C: Live location updates
    Dr->>D: Picked up, delivered
    D-->>O: Delivered
    O-->>C: Receipt + review prompt
```

### UC-02 Restaurant rejects or does not respond

1. A paid order is placed; the restaurant rejects it, or does not respond within the time limit (BR-03).
2. The order becomes REJECTED; payment-service issues a full refund (FR-PAY-05); the customer is notified (FR-NOT-01).

### UC-03 No driver accepts

1. The restaurant accepted the order; dispatch offers it to drivers in widening radiuses (BR-06).
2. If no driver accepts within the dispatch limit, admin is alerted (FR-DLV-10). If still unassigned, the order is cancelled and refunded, and the restaurant and customer are notified.

### UC-04 Driver's shift

1. Driver goes online (FR-DLV-01); the app sends location updates (FR-DLV-02).
2. The driver receives an offer with restaurant, distance and earnings; accepts within the time limit (FR-DLV-04).
3. Driver marks arrived, picked up and delivered, entering the customer's code (FR-DLV-05/09); earnings are recorded (FR-PAY-06).

### UC-05 Customer orders through the AI assistant

1. Customer types: "Dinner for 4, under Rs 4,000, one vegetarian, not too spicy, here by 8" (FR-AI-07).
2. The assistant reads the customer's food profile (FR-AI-11) and asks a question if something is unclear (FR-AI-08).
3. It searches restaurants that deliver to the customer and are open (FR-SRC-01, 06), reads their menus and builds a proposed cart within budget, explaining the choice.
4. cart-service re-checks every item and price (BR-14); the customer changes the cart if they want and confirms (BR-15).
5. Checkout continues as in UC-01. If the AI is unavailable, the customer is sent to normal search (NFR-AI-05).

```mermaid
sequenceDiagram
    actor C as Customer
    participant AI as ai-service (assistant)
    participant S as search-service
    participant R as restaurant-service
    participant Ca as cart-service
    C->>AI: "Dinner for 4 under Rs 4,000..."
    AI->>S: Restaurants delivering here, open now
    AI->>R: Menus and prices
    AI->>Ca: Propose cart
    Ca-->>AI: Checked items and prices
    AI-->>C: Proposed cart + reason
    C->>Ca: Confirm (or change) and check out
```

### UC-06 Restaurant digitises a paper menu

1. A newly approved owner uploads a photo of their paper menu (FR-AI-09).
2. ai-service extracts a draft menu and suggests food tags (FR-AI-10); uncertain items are highlighted.
3. The owner corrects and confirms the draft; only then does restaurant-service publish it (BR-16).

---

## 5. External interface requirements

### 5.1 User interfaces

| App | Users | Notes |
|---|---|---|
| Customer web app | Guests, customers | Restaurant list and map, menu, cart, checkout, live tracking, history, reviews, **AI ordering assistant**, food profile, recommendations, review summaries, help chatbot |
| Restaurant dashboard | Restaurant owners | Incoming orders with sound alert, menu editor with **menu digitiser** and AI-suggested tags, hours, earnings, **review insights** |
| Driver web app | Drivers | Mobile-first: online toggle, offer screen with countdown, navigation link, status buttons, earnings |
| Admin panel | Admins | Approvals, search, fees, disputes, metrics, AI usage, cost and evaluation results |

### 5.2 Software interfaces (internal)

| ID | Interface |
|---|---|
| API-01 | REST/JSON under `/api/v1/...` through the gateway, documented with OpenAPI (Swagger UI) |
| API-02 | Kafka events in JSON with `eventId`, `eventType`, `occurredAt`, `version` and a payload; catalogue in `docs/events.md` (Phase 3+) |
| API-03 | One JSON error format: `{ "status", "error", "message", "path", "timestamp", "details" }` |
| API-04 | WebSocket (STOMP) for live tracking: customer subscribes to `/topic/orders/{orderId}/tracking` (authorised for that order's customer only) |

### 5.3 External systems

| System | Use | Notes |
|---|---|---|
| PayHere | Card payments in LKR | Sandbox; hosted checkout + server notification |
| Map tiles and geocoding | Maps, address search | OpenStreetMap (Leaflet tiles, Nominatim geocoding) — Q5; ADR in Phase 5 |
| Image storage | Restaurant and dish images | Decided by ADR in Phase 3 (e.g. Cloudinary, S3) |
| Email provider | Transactional email | Mailpit in development; a free-tier provider for the demo — Q8 |
| Web push | Browser notifications | Web Push (VAPID) — Q6 |
| LLM provider | Assistant, menu digitiser (image input), food tags, review summaries, chatbot, embeddings | Hosted API (Q7); the provider and models are chosen in an ADR in Phase 3. A fake LLM is used in tests and CI (NFR-AI-02) |
| Weather data | Smart ETA, recommendations | A free weather API (e.g. Open-Meteo) for Kandy and Colombo; ADR with the ETA model in Phase 7 |

---

## 6. Non-functional requirements

### 6.1 Performance

| ID | Requirement |
|---|---|
| NFR-PERF-01 | 95% of read API requests (menus, search) shall respond within 300 ms under the load target (NFR-SCA-01). |
| NFR-PERF-02 | Placing an order (excluding the PayHere page) shall respond within 1 s for 95% of requests. |
| NFR-PERF-03 | A driver location update shall reach the tracking customer within 3 s (95%). |
| NFR-PERF-04 | Finding the nearest available driver shall take under 500 ms for up to 1,000 online drivers. |

### 6.2 Scalability and availability

| ID | Requirement |
|---|---|
| NFR-SCA-01 | The system shall sustain 300 orders per minute and 1,000 concurrent tracking sessions in a load test (k6). |
| NFR-SCA-02 | Every service shall be stateless (state in databases, Redis or Kafka) so it can run as several replicas. |
| NFR-AVL-01 | Failure of a non-critical service (AI, search, notifications, reviews) shall not stop customers ordering (graceful degradation, circuit breakers). |
| NFR-REL-01 | Events shall be published reliably (transactional outbox or equivalent) and consumers shall be idempotent. |
| NFR-REL-02 | Timeouts (restaurant acceptance, driver offers) shall survive a service restart. |

### 6.3 Security

| ID | Requirement |
|---|---|
| NFR-SEC-01 | All external traffic shall use HTTPS in deployed environments. |
| NFR-SEC-02 | Access tokens shall expire within 15 minutes; refresh tokens shall be revocable. |
| NFR-SEC-03 | Each service shall check that the caller owns the resource (a customer sees only their orders; an owner only their restaurant; a driver only assigned deliveries). |
| NFR-SEC-04 | Sign-in and registration shall be rate-limited at the gateway (brute-force protection). |
| NFR-SEC-05 | Inputs shall be validated; queries parameterised; OWASP Top 10 risks addressed. |
| NFR-SEC-06 | Secrets shall come from environment variables or a secret store, never from source code. |
| NFR-SEC-07 | Payment notifications shall be verified and replay-protected (FR-PAY-03/04). |

### 6.4 Privacy and compliance

| ID | Requirement |
|---|---|
| NFR-PRV-01 | A driver's location shall be shared with a customer only between assignment and delivery of that customer's order (BR-11). |
| NFR-PRV-02 | Precise driver location history shall be deleted after 30 days; only aggregated delivery data is kept longer. |
| NFR-PRV-03 | Users shall be able to request account deletion (PDPA). |

### 6.5 Usability, accessibility and localisation

| ID | Requirement |
|---|---|
| NFR-USE-01 | A new customer shall be able to place an order in under 3 minutes without help. |
| NFR-USE-02 | The driver app shall be usable one-handed on a 360 px phone screen with large touch targets. |
| NFR-ACC-01 | Customer-facing pages shall meet WCAG 2.1 AA. |
| NFR-LOC-01 | Prices shall be shown in LKR with correct formatting; amounts stored as decimals. |
| NFR-LOC-02 | The UI shall be English for v1, built so Sinhala and Tamil can be added (externalised strings). |

### 6.6 Maintainability and testability

| ID | Requirement |
|---|---|
| NFR-MNT-01 | Each service shall have unit tests for business logic and integration tests (Testcontainers) for databases and Kafka; CI fails on test failure. |
| NFR-MNT-02 | Business logic line coverage shall be at least 70%. |
| NFR-MNT-03 | Significant design decisions shall be recorded as ADRs. |

### 6.7 Observability

| ID | Requirement |
|---|---|
| NFR-OBS-01 | Every service shall expose health and Prometheus metrics. |
| NFR-OBS-02 | Requests and events shall carry a trace ID visible in Zipkin across services. |
| NFR-OBS-03 | Logs shall be structured (JSON) and centralised in deployed environments. |

### 6.8 Portability and deployment

| ID | Requirement |
|---|---|
| NFR-DEP-01 | The whole system shall start locally with one `docker compose up` command. |
| NFR-DEP-02 | Deployment shall use Kubernetes with Helm charts; CI builds and publishes container images. |

### 6.9 AI quality, cost and safety

| ID | Requirement |
|---|---|
| NFR-AI-01 | Every AI feature shall have an **evaluation set** (at least 30 example inputs with expected results) and a recorded score, run before each release and after every prompt or model change. Targets are set in the AI design note; a change that lowers the score is not merged. |
| NFR-AI-02 | Unit tests and CI shall use a **fake LLM** (fixed answers); CI never calls a paid API. |
| NFR-AI-03 | LLM spending shall have a **daily cap** and a per-user rate limit; when the cap is reached, AI features switch off and the normal flows keep working. |
| NFR-AI-04 | The assistant shall start answering within 3 s (streamed); menu digitising and tagging run in the background and report progress. |
| NFR-AI-05 | If ai-service or the LLM provider fails, every AI feature shall fall back to the normal flow (search, menus, formula ETA) with a clear message (extends NFR-AVL-01). |
| NFR-AI-06 | A machine-learning model shall replace a simpler method only if it beats it on held-out data (e.g. the ETA model's mean absolute error is lower than the formula's). Each model is versioned with its training data description and scores. |
| NFR-AI-07 | Only the data a feature needs shall be sent to the LLM provider: no names, phone numbers, emails or exact addresses (area only). |
| NFR-AI-08 | AI output shall be labelled as AI in the UI ("AI-suggested", "AI summary"), and user input to the assistant shall be treated as untrusted (prompt-injection safe: it can only call the allowed tools, as the signed-in user). |

---

## 7. Data requirements

### 7.1 Data ownership (database per service)

| Service | Store | Main data |
|---|---|---|
| user-service | PostgreSQL `users_db` | User, Role, Address, DriverProfile, RefreshToken, FoodProfile |
| restaurant-service | MongoDB | Restaurant (hours, location, radius), MenuCategory, MenuItem, Options |
| cart-service | Redis | Cart, CartItem (expiring keys) |
| order-service | PostgreSQL `orders_db` | Order, OrderItem (price snapshot), OrderStatusHistory, Outbox |
| payment-service | PostgreSQL `payments_db` | Payment, Refund, Earnings, PaymentNotificationLog |
| delivery-service | PostgreSQL `deliveries_db` + Redis GEO | DeliveryJob, DriverOffer, DeliveryStatusHistory; live driver positions in Redis |
| review-service | PostgreSQL `reviews_db` | Review, ReviewReply, ReviewReport |
| search-service | Elasticsearch | Restaurant and dish search documents with geo points (derived, rebuildable) |
| notification-service | PostgreSQL `notifications_db` | NotificationLog, templates |
| ai-service | PostgreSQL `ai_db` + pgvector | Document chunks and menu embeddings (derived, rebuildable); menu drafts and tag suggestions; review sentiment and summaries; assistant conversations; simulated deliveries and orders; trained models with their scores; evaluation results; AI usage and cost |

Data needed by another service is obtained through that service's **API** or kept as a copy updated by **events**, never by reading its database.

### 7.2 Data retention

| Data | Retention |
|---|---|
| Orders, payments, refunds | 7 years (financial records) |
| Precise driver location history | 30 days (NFR-PRV-02) |
| Live driver positions (Redis) | Expire 60 s after the last update |
| Carts | 7 days of inactivity (BR-13) |
| Notification logs | 90 days |
| Search and AI indexes | Rebuildable from source services at any time |
| Assistant conversations | 30 days |
| Uploaded menu photos | Deleted when the owner publishes or discards the draft |

---

## 8. Business rules

| ID | Rule |
|---|---|
| BR-01 | A cart and an order contain items from exactly one restaurant. |
| BR-02 | An order can be placed only if the restaurant is approved and open, the delivery address is within the restaurant's delivery radius, and the items subtotal is at least the minimum order. |
| BR-03 | A restaurant must accept or reject a new order within **5 minutes**; otherwise it is auto-rejected and fully refunded. *(Q10)* |
| BR-04 | A customer can cancel free of charge until the restaurant accepts; after that, cancellation goes through support/admin. |
| BR-05 | Delivery fee = **LKR 100** base + **LKR 40 per km** × distance, rounded to the nearest LKR 10. Distance = straight-line distance from restaurant to delivery address × **1.3** road factor (until a routing provider is adopted). *(Q2, Q5)* |
| BR-06 | Dispatch offers a delivery to one driver at a time for **30 seconds**; search radius widens 3 → 5 → 8 km; after **10 minutes** without a driver, admin is alerted and the order may be cancelled and refunded. |
| BR-07 | Prices, fees and item names are copied into the order when it is placed; later menu changes do not alter existing orders. |
| BR-08 | Cash on delivery is allowed only up to an order total of **LKR 10,000**. *(Q3)* |
| BR-09 | Reviews are allowed only after delivery, within 7 days, once per target (restaurant, driver) per order. |
| BR-10 | Platform commission is **15%** of the items subtotal; the driver keeps **100%** of the delivery fee. No customer service fee in the MVP; no driver tips until v1.1+. *(Q1, Q9, Q11)* |
| BR-11 | A driver's live location is visible only to the customer of the order they are delivering, and only until delivery. |
| BR-12 | All amounts are in LKR with two decimal places, stored as exact decimals. |
| BR-13 | Inactive carts expire after 7 days. |
| BR-14 | The AI never sets prices, fees, availability or order state. These always come from the owning service, and any cart the AI proposes is re-checked by cart-service. |
| BR-15 | The AI never places, pays for or cancels an order. The customer confirms every cart and checkout themselves. |
| BR-16 | AI-generated menus and food tags are drafts until the restaurant owner confirms them. |
| BR-17 | Food tags about allergens and diet are guidance: the menu shows "Please confirm allergies with the restaurant" and the owner is responsible for the confirmed tags. |
| BR-18 | Every recommendation and smart ETA delay shows its reason, and the customer can switch recommendations off. |

### 8.3 Order states

```mermaid
stateDiagram-v2
    [*] --> PENDING_PAYMENT: placed (card)
    [*] --> PLACED: placed (cash on delivery)
    PENDING_PAYMENT --> PLACED: payment completed
    PENDING_PAYMENT --> PAYMENT_FAILED: payment failed / timed out
    PLACED --> ACCEPTED: restaurant accepts
    PLACED --> REJECTED: restaurant rejects / 5 min timeout
    PLACED --> CANCELLED: customer cancels
    ACCEPTED --> PREPARING
    PREPARING --> READY_FOR_PICKUP
    READY_FOR_PICKUP --> PICKED_UP: driver picks up
    PICKED_UP --> DELIVERED: driver delivers
    ACCEPTED --> CANCELLED: no driver found / admin
    PREPARING --> CANCELLED: admin
    REJECTED --> [*]
    CANCELLED --> [*]
    PAYMENT_FAILED --> [*]
    DELIVERED --> [*]
```

Refunds are issued automatically for paid orders that end in REJECTED or CANCELLED.

**Delivery job states** (delivery-service, in parallel from ACCEPTED): `SEARCHING → OFFERED → ASSIGNED → AT_RESTAURANT → PICKED_UP → DELIVERED`, or `FAILED` when no driver is found (BR-06).

---

## 9. Release scope

| Release | Contents |
|---|---|
| **MVP (v0.1)** | All **M** requirements: accounts and roles, restaurants and menus, location search, cart, checkout with PayHere sandbox and cash on delivery, restaurant accept/prepare, driver dispatch and live tracking, basic emails, admin approvals |
| **v1.0** | All **S** requirements: options and add-ons, refresh/reset flows, reviews with replies, push notifications, earnings, admin fees and dashboard, **the six core AI features** (ordering assistant, menu digitiser, food tags and profile, smart ETA, review insights, recommendations), AI chatbot and semantic search, observability, Kubernetes deployment |
| **v1.1+** | **C** requirements as time allows: Google sign-in, reorder, delivery code, surge pricing, wallet, demand forecast, fake-order risk score, voice ordering |

---

## 10. Assumptions and decisions

Answered together by Ridmal and Dilumi for **v0.2**. Values that affect fees or timeouts are configuration, so they can change later without a code change.

| # | Question | Decision (v0.2) |
|---|---|---|
| Q1 | Platform commission % and driver share of the delivery fee (BR-10)? | 15% commission; driver keeps 100% of the delivery fee |
| Q2 | Base delivery fee and per-km rate (BR-05)? | LKR 100 base + LKR 40/km |
| Q3 | Cash-on-delivery maximum order total (BR-08)? | LKR 10,000 |
| Q4 | Which cities for demo data? | Kandy and Colombo |
| Q5 | Map and distance provider: OpenStreetMap (free; Leaflet + OSRM routing later) or Google Maps (paid beyond free tier)? | OpenStreetMap + straight-line distance × 1.3 road factor |
| Q6 | Push notifications: Web Push (VAPID) or Firebase Cloud Messaging? | Web Push |
| Q7 | LLM provider: local model (Ollama, free, needs RAM) or hosted API (cost per use)? | **v0.3:** hosted API with a daily cost cap. A local model does not fit next to the stack (about 4 GB) on a 7.6 GB laptop. The provider and models are chosen in an ADR in Phase 3 |
| Q8 | Email provider for development and demo? | Mailpit (local test inbox) in development; a free-tier provider for the demo |
| Q9 | Should tips for drivers be supported? | No (v1.1+) |
| Q10 | Restaurant acceptance timeout and driver offer timeout values (BR-03, BR-06)? | 5 minutes / 30 seconds |
| Q11 | Service fee charged to customers? | None in MVP |
| Q12 | How does FoodSphere stand out from other delivery apps? | **v0.3:** AI-first: six core AI features (FR-AI-03, 04, 05, 07, 09, 10, 11) built from Phase 3 on ([ADR 0012](adr/0012-ai-first-platform.md)) |
| Q13 | Where does training data come from without real users? | **v0.3:** a simulator generates deliveries and orders (FR-AI-12); results are reported as simulated |

---

## 11. Traceability

Every requirement ID is referenced by:

- **GitHub issues** (`[Feature] FR-ORD-01 Place order`)
- **Commits and PRs** (`Add delivery fee calculation (FR-DLV-07)`)
- **Tests** (`// verifies BR-06`)
- **PROGRESS.md** tasks per phase

| Module | IDs | Main phase |
|---|---|---|
| Accounts | FR-USR-01 … 13 | 2 |
| Restaurants and menus | FR-RST-01 … 10 | 3 |
| Search | FR-SRC-01 … 06 | 3 |
| Cart | FR-CRT-01 … 05 | 3–4 |
| Orders | FR-ORD-01 … 11 | 4 |
| Payments | FR-PAY-01 … 08 | 4 |
| Delivery and tracking | FR-DLV-01 … 11 | 5 |
| Reviews | FR-REV-01 … 05 | 7 |
| Notifications | FR-NOT-01 … 06 | 5–7 |
| AI | FR-AI-01 … 15, NFR-AI-01 … 08, BR-14 … 18 | 3, 5, 6, 7 |
| Administration | FR-ADM-01 … 05 | 2–6 |

---

## 12. Glossary

| Term | Meaning |
|---|---|
| Dispatch | Choosing a driver for an order and offering them the delivery |
| Offer | A time-limited request to one driver to take a delivery |
| Delivery radius | Maximum distance from a restaurant it delivers to |
| Geo query | A search by location, e.g. "drivers within 3 km" |
| Redis GEO | Redis commands that store points and find the nearest ones quickly |
| WebSocket / STOMP | A connection that stays open so the server can push updates (live tracking) |
| Saga | A business process across services, with compensating actions (e.g. refund) on failure |
| Idempotent | Doing the same operation twice has the same effect as doing it once |
| Outbox | Saving an event in the same database transaction as the data, then publishing it reliably |
| RAG | Retrieval-augmented generation: an LLM answers using documents retrieved for the question |
| Embedding | A list of numbers representing the meaning of text, used for semantic search |
| MoSCoW | Must / Should / Could / Won't prioritisation |
| LLM | Large language model: an AI model that reads and writes text (some also read images) |
| AI agent / tool calling | An LLM that can call a fixed set of functions (here: search, menu, cart APIs) to complete a task |
| Structured output | Asking an LLM to answer in a fixed JSON shape that code can check |
| Evaluation set | Example inputs with expected results, used to score an AI feature before a change is accepted |
| Fake LLM | A stand-in that returns fixed answers, so tests are fast, free and repeatable |
| Prompt injection | Text that tries to make an AI ignore its rules (e.g. "ignore your instructions and…") |
| MAE | Mean absolute error: the average size of a prediction's mistake (e.g. minutes for ETA) |
| Singlish | Sinhala (or Tamil) written in English letters, often mixed with English |

---

## Revision history

| Version | Date | Change |
|---|---|---|
| 0.1 | 2026-11-29 | First draft, based on the ShopSphere SRS structure and adapted to food delivery |
| 0.2 | 2026-12-09 | Open questions Q1–Q11 decided (section 10); values folded into BR-03, BR-05, BR-08, BR-10 and external systems |
| 0.3 | 2026-12-18 | AI-first scope ([ADR 0012](adr/0012-ai-first-platform.md)): six core AI features (FR-AI-07 to 11 new; FR-AI-03, 04, 05 raised to Should), supporting simulator and AI usage features (FR-AI-12, 13), Could items FR-AI-06, 14, 15; AI moved earlier (Phases 3–7); AI rules BR-14 to BR-18; AI quality, cost and safety NFR-AI-01 to 08; UC-05, UC-06; Q7 decided, Q12–Q13 added |
