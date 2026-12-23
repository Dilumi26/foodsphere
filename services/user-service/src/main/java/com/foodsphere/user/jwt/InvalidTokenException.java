package com.foodsphere.user.jwt;

/**
 * An access token failed a check: bad signature, expired, wrong issuer, malformed or missing claims.
 *
 * <p>The message is the same for every reason on purpose: telling a caller <em>why</em> a token
 * was rejected helps an attacker more than a user. The cause keeps the detail for our logs.
 * The error handler turns this into {@code 401 Unauthorized}.
 */
public class InvalidTokenException extends RuntimeException {

    InvalidTokenException(Throwable cause) {
        super("Access token is invalid or expired", cause);
    }

    InvalidTokenException() {
        this(null);
    }
}
