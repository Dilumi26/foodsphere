package com.foodsphere.user.common;

import org.springframework.http.HttpStatus;

/**
 * {@code 409 CONFLICT}: the request clashes with the current state, for example an application
 * that was already reviewed (agreement §6). Duplicates have their own codes, such as
 * {@code EMAIL_TAKEN}.
 */
public class ConflictException extends ApiException {

    public static final String CODE = "CONFLICT";

    /** @param message for people, such as {@code "This application was already reviewed."} */
    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, CODE, message);
    }
}
