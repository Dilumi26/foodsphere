package com.foodsphere.user.jwt;

import java.time.Duration;
import java.time.Instant;

/**
 * A newly created access token, as login and refresh return it (agreement §4: {@code accessToken},
 * {@code expiresIn}).
 *
 * @param value     the signed JWT, sent as {@code Authorization: Bearer <value>}
 * @param issuedAt  the {@code iat} claim
 * @param expiresAt the {@code exp} claim
 */
public record AccessToken(String value, Instant issuedAt, Instant expiresAt) {

    /** Seconds until the token expires: the {@code expiresIn} field of the token response. */
    public long expiresInSeconds() {
        return Duration.between(issuedAt, expiresAt).toSeconds();
    }

    /** Whoever holds the token can act as the user for 15 minutes, so it never goes into a log. */
    @Override
    public String toString() {
        return "AccessToken[value=****, issuedAt=" + issuedAt + ", expiresAt=" + expiresAt + "]";
    }
}
