# 0005. Eureka for service discovery and Spring Cloud Gateway as the entry point

- **Status:** Accepted
- **Date:** 2026-11-29

## Context
With about ten services, clients should not know every service's address, and services may run as several replicas with changing addresses. Cross-cutting tasks (JWT validation, rate limiting, CORS, WebSocket proxying) should be handled in one place.

## Decision
We will use **Netflix Eureka** (Spring Cloud Netflix) as the service registry and **Spring Cloud Gateway** as the single entry point. The gateway routes `/api/v1/<area>/**` to services with `lb://<service-name>` (load-balanced through Eureka), proxies WebSocket connections for live tracking, and will validate JWTs and apply rate limits. Routes are written explicitly in the gateway's `application.yml`.

## Consequences
- The frontend uses one address; services can move or scale without client changes.
- Security and rate limiting are implemented once.
- Two more components to run, and the gateway must be highly available in production.
- In Kubernetes (Phase 8), Kubernetes Services could replace Eureka; we may revisit this in a later ADR.

## Alternatives considered
- **Kubernetes-native discovery only:** simpler in production but does not work in plain Docker Compose the same way.
- **NGINX or Kong as gateway:** powerful, but configured outside the Spring ecosystem and less integrated with Eureka.
- **Consul:** capable, but adds another technology to learn.
