package com.foodsphere.gateway.security;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings for checking access tokens (ADR 0013), bound from {@code foodsphere.jwt.*}. They must
 * match user-service, which creates the tokens. A missing or short secret stops start-up.
 *
 * @param secret    the HS256 key, from {@code JWT_SECRET}; at least 32 bytes
 * @param issuer    the {@code iss} claim every token must have
 * @param clockSkew clock difference between containers that checking tolerates
 */
@ConfigurationProperties("foodsphere.jwt")
public record JwtProperties(
        String secret,
        @DefaultValue("foodsphere-user-service") String issuer,
        @DefaultValue("30s") Duration clockSkew) {

    /** HS256 needs a key at least as long as its 256-bit hash (RFC 7518 §3.2). */
    static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException(
                    "JWT_SECRET is not set. Add it to .env (see .env.example) or to your IDE run settings.");
        }
        int length = secret.getBytes(UTF_8).length;
        if (length < MIN_SECRET_BYTES) {
            throw new IllegalArgumentException("JWT_SECRET must be at least " + MIN_SECRET_BYTES
                    + " bytes, but it is " + length + ". Generate one with: openssl rand -base64 48");
        }
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException("foodsphere.jwt.issuer must not be blank");
        }
        if (clockSkew == null || clockSkew.isNegative()) {
            throw new IllegalArgumentException("foodsphere.jwt.clock-skew must not be negative");
        }
    }

    /** A record prints every field by default; never let the secret reach a log. */
    @Override
    public String toString() {
        return "JwtProperties[secret=****, issuer=" + issuer + ", clockSkew=" + clockSkew + "]";
    }
}
