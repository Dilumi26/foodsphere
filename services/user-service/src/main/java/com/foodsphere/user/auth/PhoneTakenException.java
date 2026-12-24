package com.foodsphere.user.auth;

import com.foodsphere.user.common.ApiException;
import org.springframework.http.HttpStatus;

/** {@code 409 PHONE_TAKEN}: another account already uses this phone number (FR-USR-04). */
public class PhoneTakenException extends ApiException {

    public static final String CODE = "PHONE_TAKEN";

    public PhoneTakenException() {
        super(HttpStatus.CONFLICT, CODE, "An account with this phone number already exists.");
    }

    public PhoneTakenException(Throwable cause) {
        super(HttpStatus.CONFLICT, CODE, "An account with this phone number already exists.", cause);
    }
}
