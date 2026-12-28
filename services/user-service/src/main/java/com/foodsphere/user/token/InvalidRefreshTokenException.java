package com.foodsphere.user.token;

import com.foodsphere.user.common.ApiException;
import org.springframework.http.HttpStatus;

/**
 * {@code 401 INVALID_REFRESH_TOKEN}: the refresh token is unknown, expired, revoked or reused
 * (agreement §6). One message for every reason, so it reveals nothing. Used by refresh and
 * sign-out (issue #35).
 */
public class InvalidRefreshTokenException extends ApiException {

    public static final String CODE = "INVALID_REFRESH_TOKEN";

    public InvalidRefreshTokenException() {
        super(HttpStatus.UNAUTHORIZED, CODE, "Your session has ended. Sign in again.");
    }
}
