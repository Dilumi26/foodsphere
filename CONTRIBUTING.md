# Contributing to FoodSphere

This guide covers setup, the daily workflow and the conventions we follow. New to the project? Start with the [onboarding guide](docs/ONBOARDING.md).

## 1. Set up your machine

| Tool | Version | Notes |
|---|---|---|
| JDK | **25** (Eclipse Temurin) | Tick "Set JAVA_HOME" in the installer. Maven is **not** needed — use the wrapper (`mvnw`) |
| Docker Desktop | Latest | Uses WSL 2 on Windows; give it ~10 GB RAM in `%USERPROFILE%\.wslconfig`; keep its disk image on a drive with free space |
| Node.js | 22 LTS | Frontend (Phase 6) |
| Python | 3.12+ | ai-service (Phase 7) |
| Git client | Any | Command line or GitHub Desktop |
| IDE | IntelliJ IDEA Community or VS Code (Java extension pack) | Open the repository root |

```bash
git clone https://github.com/Dilumi26/foodsphere.git
cd foodsphere
cp .env.example .env            # Windows: copy .env.example .env
./mvnw clean verify             # Windows: .\mvnw.cmd clean verify
docker compose up -d --build    # first run builds all 12 service images (several minutes)
docker compose ps               # wait until all are (healthy)
```

Then open the Eureka dashboard at http://localhost:8761 (every Spring service listed as UP) and call the API through the gateway at http://localhost:8080. To run one service from your IDE instead, stop its container first (`docker compose stop user-service`): both use the same port.

**Common problems** (all met in ShopSphere or FoodSphere)
- `./mvnw: Permission denied` on macOS/Linux → `chmod +x mvnw`. CI does this automatically.
- `mvnw.cmd` fails with "fail to move MAVEN_HOME" on Windows → antivirus is scanning the download; run it again, or copy a Maven folder into `~/.m2/wrapper/dists/apache-maven-<version>/<hash>/`.
- Image downloads fail with "short read … unexpected EOF" or "TLS handshake timeout" → run `docker compose pull --ignore-buildable` again (repeat until it succeeds), then `docker compose up -d`.
- Docker build fails with "read-only file system" or "input/output error" → the drive holding Docker's disk image is full. Free space, or move it: Docker Desktop → Settings → Resources → Advanced → Disk image location (quit Docker Desktop fully and run `wsl --shutdown` first if the move says "file in use").
- A service logs `password authentication failed` or `database "..._db" does not exist` → your Postgres volume was created before the init script (or before a `*_DB_PASSWORD` change). Init scripts run only on an empty volume: `docker compose down`, `docker volume rm foodsphere_postgres-data`, `docker compose up -d` (deletes local Postgres data).
- `$'\r': command not found` from a shell script → the file has Windows line endings. `.gitattributes` prevents this for committed files; re-checkout or convert the file to LF.
- A container fails with "port is already allocated" or "address already in use" → something on your machine already uses that port (often a PostgreSQL installed on Windows, on 5432). Change the matching `*_PORT` in `.env`, for example `POSTGRES_PORT=5433`, then `docker compose up -d`. Containers still reach each other on the normal ports (`postgres:5432`); only your machine's side changes.
- Containers restart, show `(unhealthy)`, or exit with code 137 → Docker is out of memory. The stack needs about 4 GB. Give Docker more memory in `%USERPROFILE%\.wslconfig` (then `wsl --shutdown`), or lower `SPRING_MEM_LIMIT` in `.env` (`384m` works on a 7.6 GB laptop).
- The gateway answers `503 Service Unavailable` right after start-up → it has not yet fetched the service list from Eureka (it refreshes about every 30 seconds). Wait half a minute and try again.

## 2. Pick something to work on

- Work is tracked as **GitHub Issues** on the project board, linked to SRS requirement IDs (e.g. `FR-DLV-03`).
- Assign yourself before starting.
- Check [docs/PROGRESS.md](docs/PROGRESS.md) for the current phase and the owner of each task.

## 3. Branches

Never commit directly to `main`. Create a branch from the latest `main` (pull first), with the **issue number** after the type:

| Type | Pattern | Example |
|---|---|---|
| Feature | `feature/<issue>-<short-name>` | `feature/31-driver-dispatch` |
| Bug fix | `fix/<issue>-<short-name>` | `fix/42-delivery-fee-rounding` |
| Documentation | `docs/<issue>-<short-name>` | `docs/18-srs-v0.3` |
| Build, CI, tooling | `chore/<issue>-<short-name>` | `chore/12-ci` |

The issue number moves the card on the project board automatically:

| You do | The card moves to | How |
|---|---|---|
| Push the new branch (`git push -u origin chore/12-ci`) | **In Progress** | [project-in-progress.yml](.github/workflows/project-in-progress.yml) |
| Open a PR whose description says `Closes #12` | **In Review** | Board workflow "Pull request linked to issue" |
| Merge the PR (issue #12 closes) | **Done** | Board workflow "Pull request merged" / "Item closed" |

A branch without an issue number (`docs/fix-typo`) still works; the board just isn't touched.

## 4. Commits

- Summary in the **imperative mood**, ≤ 72 characters: `Add nearest-driver search`, not `added stuff`.
- One logical change per commit.
- Mention requirement IDs or issues: `Add delivery fee calculation (FR-DLV-07, #31)`.
- Never commit secrets, `.env`, `target/`, `node_modules/`, model files or generated PDFs. Committed a secret by mistake? See [SECURITY.md](SECURITY.md): rotate it first.
- Found a security problem? Report it privately as [SECURITY.md](SECURITY.md) describes, never in a public issue.

## 5. Pull requests

1. Push your branch and open a PR into `main`; complete the template checklist.
2. **CI must be green.**
3. The **other person reviews** and approves. Ask "why?" freely; reviewing is how we learn each other's parts.
4. The author merges after approval and deletes the branch.

Keep PRs small (ideally under ~400 changed lines). Update docs in the same PR.

## 6. Code conventions (Java services)

**Package layout** inside each service (`com.foodsphere.<service>`):

```
api/          REST controllers, WebSocket controllers, request/response DTOs
service/      business logic
domain/       entities, value objects, enums (e.g. OrderStatus)
repository/   data access (Spring Data)
config/       Spring configuration (security, Kafka, WebSocket, ...)
event/        Kafka producers, consumers, event records, outbox
exception/    exceptions and the global exception handler
```

- Controllers stay thin: validate input, call a service, map the result.
- **Constructor injection** only (no field `@Autowired`).
- Java **records** for DTOs and events; never expose entities in API responses.
- Errors use the shared JSON format (SRS API-03).
- Money is `BigDecimal` in LKR, never `double` (SRS BR-12).
- Time uses `Instant` in UTC in storage and events; convert to Asia/Colombo only for display.
- Configuration comes from `application.yml` with `${ENV_VAR:default}`; no hard-coded hosts or secrets.
- State changes go through the domain (e.g. `order.accept()`), which enforces the allowed transitions in SRS §8.3.
- Event consumers must be idempotent (store processed `eventId`s).

## 7. Tests

- Business logic gets **unit tests** (JUnit 5, Mockito); controllers get **web tests** (MockMvc).
- Databases, Redis and Kafka code get **integration tests** with Testcontainers.
- Tests run with the `test` profile and never need the Docker Compose stack.
- Reference the requirement a test verifies: `// verifies BR-06`.

**Coverage** (JaCoCo, NFR-MNT-02): `./mvnw verify` fails when the tests run less than 70% of the lines of a service, or of any single `*Service` class. Start-up, configuration and DTO classes are not counted.

- **Open the report:** run `./mvnw -pl services/user-service clean verify` (`clean` matters: JaCoCo adds to the data of earlier runs), then open `services/user-service/target/site/jacoco/index.html` in a browser. Red lines were never run by a test, yellow ones only partly.
- **In CI:** open the run's Summary page and download `coverage-report`.
- **The check failed** ("Coverage checks have not been met")? Look for the red lines in the report and test them. Don't lower the limit or exclude a class that has logic.
- **Running a few tests only:** use `test`, not `verify` (`./mvnw -pl services/user-service test -Dtest=LoginServiceTest`), or the check fails because the other tests did not run.
- **A service gets its first real logic:** add the `jacoco-maven-plugin` lines from `services/user-service/pom.xml` to its `pom.xml`.

## 8. Documentation

- Update docs in the **same PR** as the change.
- Significant decisions get an **ADR** in [docs/adr/](docs/adr/README.md).
- New or changed requirements go into [docs/SRS.md](docs/SRS.md) with a version bump.
- Tick finished tasks in [docs/PROGRESS.md](docs/PROGRESS.md) and add an update-log line.
