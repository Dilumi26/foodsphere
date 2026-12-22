# 0013. JWT access tokens and rotating refresh tokens

- **Status:** Accepted
- **Date:** 2026-12-21

## Context
FoodSphere has four roles (FR-USR-08), about ten services behind one gateway, and a frontend that will run in the browser and on phones. Every request to a protected endpoint must say who the caller is and what role they have, and both the gateway and each service must be able to check that without calling user-service every time (architecture.md: "validated at the gateway and in services").

The SRS sets the limits:

- Users sign in with email and password and get a short-lived **access token (JWT)** and a **refresh token** (FR-USR-06).
- A refresh token gives a new access token, and sign-out revokes it (FR-USR-07).
- Access tokens expire within **15 minutes**; refresh tokens must be **revocable** (NFR-SEC-02).
- Secrets come from environment variables or a secret store, never from source code (NFR-SEC-06).

The Phase 2 agreement ([phase-2-accounts.md](../agreements/phase-2-accounts.md), §5 and Q2, Q3, Q6) settled the details below. This ADR records why.

## Decision

### Access token
- We will issue a **JWT signed with HS256** (HMAC with SHA-256). The key is the `JWT_SECRET` environment variable: at least 32 random bytes. A service refuses to start if it is missing or shorter.
- **Lifetime: 15 minutes.** Checks allow 30 seconds of clock difference between containers.
- **Claims:** `iss` (`foodsphere-user-service`), `sub` (user id), `role`, `status`, `iat`, `exp`, `jti` (random id). There is **no email, phone or name**, because anyone holding a token can read its contents.
- Only **user-service creates** tokens. The **gateway** checks the signature, expiry and issuer on every protected route, and **each service checks again** with Spring Security. A service takes the user id and role only from a verified token, never from a header a client could set.

### Library
- We will use **Spring Security's built-in JWT support** (the Nimbus JOSE + JWT library that comes with its OAuth2 resource-server module):
  - user-service signs with `NimbusJwtEncoder`;
  - services verify with `NimbusJwtDecoder` as an OAuth2 resource server, so `@PreAuthorize("hasRole('ADMIN')")` works from the `role` claim;
  - the gateway, which runs on WebFlux, verifies with `NimbusReactiveJwtDecoder`.

### Refresh token
- A refresh token is **not a JWT**. It is 32 random bytes from `SecureRandom`, sent to the client as a Base64URL string.
- The database stores only its **SHA-256 hash** (`refresh_tokens.token_hash`), so a leaked database cannot be used to sign in.
- **Lifetime: 7 days.**
- **Rotation:** every `/auth/refresh` revokes the token used and issues a new one in the same **family** (one family per sign-in).
- **Reuse detection:** if a revoked token is presented again, someone has copied it, so the whole family is revoked and the user must sign in again.
- Tokens are revoked on **sign-out, password reset, suspension and account deletion**.
- Until Phase 6 the token travels in the JSON body. Phase 6 decides with the frontend whether to move it to an `HttpOnly` cookie.

## Consequences
- **Services need no session store and no call to user-service per request.** Checking a token is a local signature check, so services stay independent (ADR 0003) and scale freely.
- **One library on every side.** The code that creates tokens and the code that checks them agree on the format by construction, and role checks use normal Spring Security annotations.
- **Every service that checks tokens holds `JWT_SECRET`.** With HS256, whoever can check a token can also create one. That is acceptable while all services are ours and run in one Compose file or cluster. The secret goes into the secret store in Phase 8 (NFR-SEC-06). The "Alternatives" section says when to switch to RS256.
- **Revocation is not instant for access tokens.** A suspended user's access token keeps working for up to 15 minutes, but refresh is refused straight away. This is accepted for the MVP. If it ever matters, we add a short block-list of `jti` values in Redis.
- **Changing `JWT_SECRET` invalidates every access token immediately.** Refresh tokens are not JWTs, so they still work: clients get a new access token on the next refresh and nobody has to sign in again. That makes rotating the secret cheap.
- **The token format is now an interface.** Changing claim names later means changing the gateway and every service together. Agreement §5 is the reference.
- **We must:** add `JWT_SECRET` to `.env.example` with a placeholder only; write unit tests for wrong signature, expiry, wrong issuer and malformed tokens (#32); and keep the shared checking code small when it moves to a shared module in Phase 3 (agreement Q4).

## Alternatives considered
- **RS256 or ES256 with a public key (JWKS endpoint):** user-service keeps a private key and publishes the public key; other services can verify but never sign. This is safer when many services, or a service outside our control, verify tokens, and it is the standard for identity providers. It means key-pair management and a JWKS endpoint that every service calls at start-up. **We will switch** (in a new ADR superseding this one) when a third party must verify our tokens, or when `JWT_SECRET` has to be shared outside our own cluster.
- **Server-side sessions (Spring Session in Redis):** revocation is instant, but every request needs a Redis lookup. Sessions also fit mobile clients and multiple services less naturally than a self-contained token.
- **Long-lived access tokens without refresh tokens:** simpler, but breaks NFR-SEC-02. A stolen token would work for days with no way to revoke it.
- **Refresh tokens as JWTs:** they would need a database row anyway to be revocable, so signing them adds nothing. A random opaque token is simpler and reveals nothing.
- **BCrypt for refresh-token hashes:** BCrypt is built for passwords, which are low-entropy. A 256-bit random token cannot be guessed, so a fast SHA-256 is enough. It also lets us look the token up by its hash, which BCrypt's random salt prevents.
- **JJWT library:** popular and pleasant to use, but an extra dependency next to the Nimbus library that Spring Security already uses for verification. With JJWT, signing and checking would go through two different libraries.
- **An external identity provider (Keycloak, Auth0):** production-grade sign-in, social login and admin screens for free, but it takes away the authentication work this project exists to teach. It is also another heavy container on laptops with 7.6 GB of RAM. We may revisit it for Google sign-in (FR-USR-12).
