package com.foodsphere.user.auth;

import com.foodsphere.user.common.ApiException;
import org.springframework.http.HttpStatus;

/**
 * {@code 401 INVALID_CREDENTIALS}: wrong email, wrong password or a deleted account, all with one
 * message, so nobody can find out which emails have accounts (agreement §6).
 */
public class InvalidCredentialsException extends ApiException {

    public static final String CODE = "INVALID_CREDENTIALS";

    public InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, CODE, "Email or password is incorrect.");
    }
}
