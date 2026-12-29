package com.foodsphere.user.auth;

import com.foodsphere.user.common.ApiException;
import org.springframework.http.HttpStatus;

/** {@code 409 LICENCE_NUMBER_TAKEN}: another driver already uses this licence number (agreement §6). */
public class LicenceNumberTakenException extends ApiException {

    public static final String CODE = "LICENCE_NUMBER_TAKEN";
    private static final String MESSAGE = "A driver with this licence number already exists.";

    public LicenceNumberTakenException() {
        super(HttpStatus.CONFLICT, CODE, MESSAGE);
    }

    public LicenceNumberTakenException(Throwable cause) {
        super(HttpStatus.CONFLICT, CODE, MESSAGE, cause);
    }
}
