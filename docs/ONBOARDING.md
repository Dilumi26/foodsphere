# Onboarding — Welcome to FoodSphere

This guide takes a team member from zero to their first merged pull request. Work through it in order and tick the boxes (copy the list into a GitHub issue assigned to yourself if you like).

| Name | GitHub | Role |
|---|---|---|
| Dilumi | Dilumi26 | Co-developer, repository owner |
| Ridmal | RidmalChamod | Co-developer |

Who owns which task: [PROGRESS.md → Team & ownership](PROGRESS.md#team--ownership).

---

## Step 1 — Access

- [ ] Repository owner: create the empty `foodsphere` repository and invite the other person (Settings → Collaborators).
- [ ] Accept the invitation (email or https://github.com/notifications).
- [ ] Clone with GitHub Desktop into a path **without spaces** (e.g. `D:\dev\foodsphere`).

## Step 2 — Tools

| Tool | Check with | Notes |
|---|---|---|
| JDK 25 (Temurin, adoptium.net) | `java -version` | Set `JAVA_HOME`. Why 25: [ADR 0004](adr/0004-java-25-and-spring-boot-4.md) |
| Docker Desktop | `docker version` | See memory and disk settings below |
| IntelliJ IDEA Community or VS Code | — | Open the repository root |
| Node.js 22 LTS | `node -v` | From Phase 6 |
| Python 3.12+ | `python --version` | From Phase 7 |

**Docker on Windows**
- Memory: create `C:\Users\<you>\.wslconfig` with the lines below, then run `wsl --shutdown` and restart Docker Desktop.
  ```ini
  [wsl2]
  memory=10GB
  processors=8
  ```
- Disk: Docker stores everything in one large file. Put it on a drive with at least 40 GB free (Docker Desktop → Settings → Resources → Advanced → Disk image location). A full drive breaks Docker ("read-only file system").

- [ ] All tools installed; check commands print the right versions.

## Step 3 — Understand the project (before Phase 1 code)

Read in this order. Aim to explain each in your own words, not to memorise.

| # | Document | Focus on |
|---|---|---|
| 1 | [README](../README.md) | What FoodSphere is; services and ports |
| 2 | [SRS](SRS.md) | Sections 1–4 fully; section 8 (business rules, order states); section 10 (open questions) |
| 3 | [architecture.md](architecture.md) | Containers diagram, order Saga, dispatch and tracking flows |
| 4 | [ADRs](adr/README.md) 0001–0011 | *Why* each technology was chosen and what it costs |
| 5 | [PROGRESS.md](PROGRESS.md) | Roadmap, your tasks, lessons from ShopSphere |
| 6 | [CONTRIBUTING.md](../CONTRIBUTING.md) | Branches, commits, pull requests, conventions |

### Self-check — can you explain these?
- [ ] What happens, service by service, from "Place order" to "Delivered"?
- [ ] What happens when the restaurant does not respond, or no driver accepts?
- [ ] Why does each service have its own database?
- [ ] Why are driver locations stored in Redis, not sent through Kafka?
- [ ] What makes a payment notification safe to receive twice?

Discuss them at the first weekly sync.

## Step 4 — First contribution

Phase 0 tasks are good first contributions: answering SRS open questions (`docs/srs-v0.2` branch), setting up the project board, branch protection.

Workflow for every task:
1. Take the GitHub issue and assign yourself.
2. GitHub Desktop: **Fetch / Pull** `main` → **New branch** (e.g. `docs/srs-v0.2`).
3. Small commits with clear messages.
4. **Push** → **Create pull request** → complete the template.
5. CI green (once it exists); the other person reviews; fix comments; **merge**.
6. Tick the task in PROGRESS.md and add an update-log line (same PR).

- [ ] First pull request merged 🎉

## How we work together

- Every change goes through a pull request reviewed by the other person.
- Pull `main` every day before starting.
- Shared files (`docker-compose.yml`, root `pom.xml`, `docs/PROGRESS.md`): keep changes small and mention them before editing.
- Weekly 30-minute sync: each person demos what they built and explains one concept they learned.
- Hard parts are pair-programmed: one types, one guides, then swap.
- Stuck for more than an hour? Ask, then add the problem and fix to CONTRIBUTING "Common problems".
