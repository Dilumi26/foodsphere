# 0008. Monorepo with a Maven multi-module build and the Maven wrapper

- **Status:** Accepted
- **Date:** 2026-11-29

## Context
A two-person team maintains about ten Java services, a Python service, a frontend, infrastructure files and documentation. Separate repositories would mean many pull requests for one change and duplicated build configuration.

## Decision
We will keep everything in **one repository**. Java services are modules of a **Maven multi-module** build: the root `pom.xml` defines the Java version, Spring Boot and Spring Cloud versions (BOMs), plugin configuration and the module list; each service's `pom.xml` inherits from it. The **Maven wrapper** (`mvnw`, `mvnw.cmd`) is committed so nobody needs Maven installed and every machine and CI use the same Maven version.

## Consequences
- One clone, one build command (`./mvnw verify`), one CI pipeline; changes across services fit in one pull request.
- Shared versions are set once in the parent.
- Services must still be independently deployable; we avoid shared "common" modules with business logic.
- The repository grows; CI can later build only changed modules.

## Alternatives considered
- **One repository per service:** strong isolation but much more overhead for a small team.
- **Gradle:** capable and faster for large builds; Maven is more common in our target companies and simpler to learn first.
