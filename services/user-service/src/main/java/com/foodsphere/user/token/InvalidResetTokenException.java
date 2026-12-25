package com.foodsphere.user.token;

import com.foodsphere.user.common.ApiException;
import org.springframework.http.HttpStatus;

/**
 * {@code 400 INVALID_TOKEN}: a password-reset link that is unknown, expired or already used
 * (agreement §6). Used by password reset (issue #36).
 */
public class InvalidResetTokenException extends ApiException {

    public static final String CODE = "INVALID_TOKEN";

    public InvalidResetTokenException() {
        super(HttpStatus.BAD_REQUEST, CODE, "This reset link is invalid or has expired. Ask for a new one.");
    }
}
