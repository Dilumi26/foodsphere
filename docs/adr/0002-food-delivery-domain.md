# 0002. Build a food delivery platform (FoodSphere) instead of continuing the e-commerce project

- **Status:** Accepted
- **Date:** 2026-11-29

## Context
We (Ridmal and Dilumi) started **ShopSphere**, a multi-vendor e-commerce marketplace, as a portfolio project. Its foundation was finished (monorepo, Eureka, gateway, Docker Compose with healthchecks, database per service, CI, documentation process) but no business features existed yet, so changing direction was cheap.

We want one large, finished project that proves backend, distributed-systems, frontend, DevOps and AI skills to employers. Multi-vendor e-commerce is a very common portfolio project. Food delivery covers the same fundamentals (accounts and roles, multi-vendor catalogue, search, cart, orders, payments, availability, reviews, notifications, admin) and adds problems that are rarer and more interesting to discuss: location-based search, **real-time driver dispatch**, **live tracking**, time-limited workflows and a three-sided marketplace (customers, restaurants, drivers). It is also directly relevant to the Sri Lankan market.

## Decision
We will build **FoodSphere**, a food delivery platform, as a **new repository**, and stop development on ShopSphere. ShopSphere is archived and kept as a reference for the foundation, documents and lessons learned. We will rebuild the foundation ourselves in FoodSphere (instead of copying it) so that both of us understand every part.

We keep ShopSphere's proven practices: SRS with requirement IDs, ADRs, C4 architecture, PROGRESS.md with owner tags, pull requests with review and CI, and documentation in the same PR as code.

## Consequences
- About two weeks to rebuild the foundation, in exchange for deeper understanding.
- New domain features to design: dispatch, tracking, timeouts, earnings.
- Scope must be controlled: advanced AI and pricing features are "Could/Won't" in the SRS until the MVP works.
- Only one project is active, so effort is not split.

## Alternatives considered
- **Continue ShopSphere:** no rework, but a more common project with fewer distinctive problems.
- **Convert the ShopSphere repository in place:** keeps history, but the repository name, documents and services would all need renaming; a clean start with a clear first commit is simpler.
- **Run both projects:** splits effort; likely neither would be finished.
