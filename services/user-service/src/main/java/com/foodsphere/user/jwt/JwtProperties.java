package com.foodsphere.user.jwt;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Access-token settings (ADR 0013, agreement §5), bound from {@code foodsphere.jwt.*} in application.yml.
 *
 * <p>The checks run while Spring binds the settings, so a missing or short {@code JWT_SECRET}
 * stops the service at start-up instead of failing on the first sign-in (NFR-SEC-06).
 *
 * @param secret         HMAC key for HS256, from the {@code JWT_SECRET} environment variable; at least 32 bytes
 * @param issuer         the {@code iss} claim; every service checks it
 * @param accessTokenTtl how long an access token lives (NFR-SEC-02: at most 15 minutes)
 * @param clockSkew      clock difference between containers that checking tolerates
 */
@ConfigurationProperties("foodsphere.jwt")
public record JwtProperties(
        String secret,
        @DefaultValue("foodsphere-user-service") String issuer,
        @DefaultValue("15m") Duration accessTokenTtl,
        @DefaultValue("30s") Duration clockSkew) {

    /** HS256 needs a key at least as long as its 256-bit hash (RFC 7518 §3.2). */
    public static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException(
                    "JWT_SECRET is not set. Add it to .env (see .env.example) or to your IDE run settings.");
        }
        // Bytes, not characters: a non-ASCII character takes more than one byte in UTF-8.
        int length = secret.getBytes(UTF_8).length;
        if (length < MIN_SECRET_BYTES) {
            throw new IllegalArgumentException("JWT_SECRET must be at least " + MIN_SECRET_BYTES
                    + " bytes, but it is " + length + ". Generate one with: openssl rand -base64 48");
        }
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException("foodsphere.jwt.issuer must not be blank");
        }
        if (accessTokenTtl == null || accessTokenTtl.isNegative() || accessTokenTtl.isZero()) {
            throw new IllegalArgumentException("foodsphere.jwt.access-token-ttl must be positive");
        }
        if (clockSkew == null || clockSkew.isNegative()) {
            throw new IllegalArgumentException("foodsphere.jwt.clock-skew must not be negative");
        }
    }

    /** A record prints every field by default; never let the secret reach a log. */
    @Override
    public String toString() {
        return "JwtProperties[secret=****, issuer=" + issuer + ", accessTokenTtl=" + accessTokenTtl
                + ", clockSkew=" + clockSkew + "]";
    }
}
