# 0004. Java 25 (LTS) and Spring Boot 4 for backend services

- **Status:** Accepted
- **Date:** 2026-11-29

## Context
The backend services need a mature, widely used platform with strong support for REST, security, data access, messaging and testing, matching what Sri Lankan employers use. Long-term support (LTS) Java versions receive years of updates; non-LTS versions are supported for only six months. Starting a new project in late 2026, the newest LTS release is **Java 25** (September 2025). **Spring Boot 4** (November 2025, on Spring Framework 7) is the current major version; Spring Boot 3.5's free support has ended.

## Decision
We will write backend services in **Java 25** with the latest **Spring Boot 4.x** release and the matching **Spring Cloud** release train. Exact versions are confirmed on [start.spring.io](https://start.spring.io) when the parent `pom.xml` is created (Phase 1) and recorded there. Docker images use Eclipse Temurin 25.

## Consequences
- Modern language features (records, pattern matching, virtual threads) and the longest support window.
- Most learning material targets Java 17/21 and Spring Boot 3; nearly all of it still applies, but some Spring Boot 4 changes (e.g. renamed modules, Jackson 3) need checking in the official migration notes.
- Both developers install JDK 25 (Temurin) and set `JAVA_HOME`.
- The ai-service uses Python, chosen separately for its AI libraries.

## Alternatives considered
- **Java 21 + Spring Boot 3.5:** very well documented, but 3.5 is out of free support, and starting on an older major version means an upgrade during the project.
- **Kotlin, Go, Node.js/NestJS, .NET:** all capable; Java/Spring is the most common requirement in our target job market.
