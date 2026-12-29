package com.foodsphere.user.auth;

import com.foodsphere.user.common.ApiException;
import org.springframework.http.HttpStatus;

/** {@code 409 LICENCE_PLATE_TAKEN}: another driver already uses this licence plate (agreement §6). */
public class LicencePlateTakenException extends ApiException {

    public static final String CODE = "LICENCE_PLATE_TAKEN";
    private static final String MESSAGE = "A driver with this licence plate already exists.";

    public LicencePlateTakenException() {
        super(HttpStatus.CONFLICT, CODE, MESSAGE);
    }

    public LicencePlateTakenException(Throwable cause) {
        super(HttpStatus.CONFLICT, CODE, MESSAGE, cause);
    }
}
