package com.foodsphere.user.common;

import org.springframework.http.HttpStatus;

/**
 * An error the client caused and can act on, such as a duplicate email.
 *
 * <p>Each subclass fixes its HTTP status and its {@code error} code from agreement §6.
 * {@link GlobalExceptionHandler} turns it into the shared error JSON, so controllers and
 * services just throw it.
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    protected ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    protected ApiException(HttpStatus status, String code, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    /** The fixed code for the frontend, such as {@code EMAIL_TAKEN}. */
    public String getCode() {
        return code;
    }
}
