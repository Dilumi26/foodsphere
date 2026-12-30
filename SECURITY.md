# Security policy

FoodSphere handles accounts, passwords, addresses, live locations and payments, so we take security reports seriously. Thank you for helping keep the project and its users safe.

## Supported versions

FoodSphere is in active development and has no releases yet. Only the latest code on `main` gets security fixes.

| Version | Supported |
|---|---|
| `main` (latest) | Yes |
| Older commits, forks | No |

## Reporting a vulnerability

**Please do not open a public issue, pull request or discussion for a security problem.** Public reports show the problem to everyone before it is fixed.

Report it privately through GitHub instead:

1. Open the repository's **Security** tab.
2. Click **Report a vulnerability**.
3. Fill in the form. Only the maintainers can see it.

Please include:

- the affected service or file (for example `user-service`, `api-gateway`, `docker-compose.yml`);
- what an attacker could do, and what they need first (an account, a role, network access);
- steps to reproduce, or a proof of concept;
- the commit you tested (`git rev-parse HEAD`);
- any fix you suggest.

## What happens next

FoodSphere is maintained by two people, so these are targets, not guarantees:

| Step | Target |
|---|---|
| We confirm we received your report | within 5 days |
| We tell you whether we accept it and how serious it is | within 14 days |
| We fix an accepted problem on `main` | critical or high: as soon as possible; others: in the normal order of work |

We keep you updated in the private advisory, agree a disclosure date with you, and publish a GitHub Security Advisory once the fix is on `main`. We credit you in the advisory unless you ask us not to.

## Scope

**In scope**
- Code in this repository: the Spring Boot services, the API gateway, `ai-service`, the frontend (when added)
- Authentication and authorization: JWTs, refresh tokens, roles ([ADR 0013](docs/adr/0013-jwt-and-refresh-tokens.md))
- Docker, Docker Compose, Kubernetes and CI configuration in this repository
- Secrets or personal data committed to the repository

**Out of scope**
- Vulnerabilities in third-party libraries or images: report them to their maintainers. Tell us too if FoodSphere uses the affected part.
- The example passwords in `.env.example`: they are for local development only and must never be used anywhere else.
- PayHere sandbox behaviour, and any service we do not run
- Denial of service by flooding, spam, and social engineering of maintainers or contributors
- Reports from automated scanners with no demonstrated impact

## Safe testing

Test only against your own local copy (`docker compose up`). Do not test against anyone else's deployment, do not access or change other people's data, and stop and report as soon as you find a problem. If you follow this policy in good faith, we will not take action against you.

## How we keep FoodSphere secure

**In place now**
- **Secrets** come only from environment variables, never from source code (SRS NFR-SEC-06). Locally they live in `.env`, which is in `.gitignore`; `.env.example` holds placeholders only.
- **Dependencies** are checked weekly by [Dependabot](.github/dependabot.yml) for Maven, Python, Docker images and GitHub Actions; security updates arrive as pull requests straight away.
- **Code changes** go through pull requests with a green CI build and a review by the other maintainer; nobody pushes straight to `main`.
- **user-service and the gateway refuse to start** without a `JWT_SECRET` of at least 32 bytes ([#32](https://github.com/Dilumi26/foodsphere/issues/32)).
- **Passwords** are stored only as BCrypt hashes, never as plain text, and never appear in API responses (FR-USR-05, [#33](https://github.com/Dilumi26/foodsphere/issues/33)).
- **Input** to the API is checked against fixed rules before it is used (NFR-SEC-05, [#33](https://github.com/Dilumi26/foodsphere/issues/33)).
- **Sign-in** gives the same answer, in the same time, for an unknown email and a wrong password, so it does not reveal which emails have accounts ([#34](https://github.com/Dilumi26/foodsphere/issues/34)).
- **Access tokens** expire after 15 minutes; **refresh tokens** are stored only as SHA-256 hashes (NFR-SEC-02, [ADR 0013](docs/adr/0013-jwt-and-refresh-tokens.md), [#34](https://github.com/Dilumi26/foodsphere/issues/34)).
- **The gateway** lets a request through to a service only with a valid access token; only `/api/v1/auth/**` (except sign-out) and the health check are open, and a new route is protected by default ([#41](https://github.com/Dilumi26/foodsphere/issues/41)).
- **user-service checks the token again** on every request, so going around the gateway does not help. It takes the caller only from the verified token, checks the role on each endpoint, and lets accounts that are waiting for approval, rejected or suspended do nothing beyond seeing their own profile and signing out (FR-USR-08, NFR-SEC-03, [#38](https://github.com/Dilumi26/foodsphere/issues/38)).

**Planned (Phase 2, in progress)**
- Sign-in and registration will be limited to 5 attempts per minute per IP address and per email (NFR-SEC-04, [#41](https://github.com/Dilumi26/foodsphere/issues/41)).
- Refresh tokens will be replaced on every use, and signing out will revoke them; a reused old token will end that whole sign-in (NFR-SEC-02, [ADR 0013](docs/adr/0013-jwt-and-refresh-tokens.md), [#35](https://github.com/Dilumi26/foodsphere/issues/35)).
- Production secrets will move to a secret store with the Kubernetes deployment (Phase 8).

We move each item up to "In place now" in the pull request that builds it.

If you accidentally commit a secret, tell the maintainers at once: we rotate it first, then remove it from the history. Deleting it in a later commit is not enough.
