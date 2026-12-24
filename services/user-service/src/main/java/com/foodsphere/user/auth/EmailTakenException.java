package com.foodsphere.user.auth;

import com.foodsphere.user.common.ApiException;
import org.springframework.http.HttpStatus;

/** {@code 409 EMAIL_TAKEN}: another account already uses this email (FR-USR-04). */
public class EmailTakenException extends ApiException {

    public static final String CODE = "EMAIL_TAKEN";

    public EmailTakenException() {
        super(HttpStatus.CONFLICT, CODE, "An account with this email already exists.");
    }

    public EmailTakenException(Throwable cause) {
        super(HttpStatus.CONFLICT, CODE, "An account with this email already exists.", cause);
    }
}
