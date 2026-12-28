package com.foodsphere.user.common;

import org.springframework.http.HttpStatus;

/**
 * {@code 404 NOT_FOUND}: the thing does not exist, <em>or</em> it belongs to someone else.
 *
 * <p>Both cases get the same answer on purpose (agreement §6, NFR-SEC-03): a {@code 403} for
 * someone else's address would tell a stranger that the id exists.
 */
public class NotFoundException extends ApiException {

    public static final String CODE = "NOT_FOUND";

    /** @param message for people, such as {@code "Address not found."} */
    public NotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, CODE, message);
    }
}
