package com.foodsphere.user.token;

import java.time.Instant;

/**
 * A refresh token just created: the only moment the raw value exists. It goes to the client once;
 * the database keeps only its SHA-256 hash.
 */
public record IssuedRefreshToken(String value, Instant expiresAt) {

    /** Never print the token, even in a log line or a failed test. */
    @Override
    public String toString() {
        return "IssuedRefreshToken[value=****, expiresAt=" + expiresAt + "]";
    }
}
