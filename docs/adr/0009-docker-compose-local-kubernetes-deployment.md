# 0009. Docker Compose for local development, Kubernetes + Helm for deployment

- **Status:** Accepted
- **Date:** 2026-11-29

## Context
FoodSphere needs about ten services plus PostgreSQL, MongoDB, Redis, Elasticsearch, Kafka and observability tools. Installing all of these by hand on two Windows laptops would be slow and inconsistent. Deployment needs scaling, self-healing and rolling updates.

## Decision
**Locally**, everything runs with **Docker Compose** (`docker compose up -d`):
- every service has a multi-stage Dockerfile (Maven build stage, small JRE runtime stage);
- BuildKit cache mounts share Maven downloads between builds (`id=maven-repo,sharing=locked`);
- every container has a **healthcheck**, and services start only when their dependencies are healthy (`depends_on: condition: service_healthy`);
- shared settings use YAML anchors (`x-...` fragments);
- data lives in named volumes; secrets come from `.env` (never committed).

**For deployment** (Phase 8), we use **Kubernetes** with **Helm** charts, and GitHub Actions builds and publishes images.

## Consequences
- One command starts the whole system on any machine with Docker.
- The same images run locally and in Kubernetes.
- The full stack needs roughly 6–8 GB of RAM for Docker; on Windows this is set in `.wslconfig`. Docker's disk image should be on a drive with free space.
- Compose profiles can start only part of the stack when memory is tight.

## Alternatives considered
- **Installing tools natively:** inconsistent versions, hard to reset.
- **Kubernetes locally from day one (minikube/kind):** realistic but much slower to learn at the start; introduced in Phase 8.
