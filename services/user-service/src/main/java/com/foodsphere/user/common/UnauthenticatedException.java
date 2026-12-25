package com.foodsphere.user.common;

import org.springframework.http.HttpStatus;

/**
 * {@code 401 UNAUTHENTICATED}: the access token is missing, invalid or expired (agreement §6).
 * The app should refresh the token, or send the user to sign in.
 */
public class UnauthenticatedException extends ApiException {

    public static final String CODE = "UNAUTHENTICATED";

    public UnauthenticatedException() {
        super(HttpStatus.UNAUTHORIZED, CODE, "Sign in to continue.");
    }
}
