package com.foodsphere.user.common;

import org.springframework.http.HttpStatus;

/**
 * {@code 403 ACCESS_DENIED}: signed in, but this role may not do this (agreement §6, FR-USR-08).
 *
 * <p>Not called {@code AccessDeniedException}, so it is never mixed up with Spring Security's
 * class of that name, which arrives with role-based access (issue #38).
 * For someone else's data, throw {@link NotFoundException} instead.
 */
public class ForbiddenException extends ApiException {

    public static final String CODE = "ACCESS_DENIED";

    public ForbiddenException() {
        super(HttpStatus.FORBIDDEN, CODE, "You do not have permission to do this.");
    }
}
