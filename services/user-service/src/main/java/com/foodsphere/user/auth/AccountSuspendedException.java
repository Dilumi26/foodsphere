package com.foodsphere.user.auth;

import com.foodsphere.user.common.ApiException;
import org.springframework.http.HttpStatus;

/**
 * {@code 403 ACCOUNT_SUSPENDED}: the password was right, but an admin suspended the account
 * (agreement §2). Only sent after the password matched, so it cannot be used to probe accounts.
 */
public class AccountSuspendedException extends ApiException {

    public static final String CODE = "ACCOUNT_SUSPENDED";

    public AccountSuspendedException() {
        super(HttpStatus.FORBIDDEN, CODE, "This account is suspended. Contact support.");
    }
}
