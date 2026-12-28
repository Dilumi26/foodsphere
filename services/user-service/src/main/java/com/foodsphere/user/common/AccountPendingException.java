package com.foodsphere.user.common;

import org.springframework.http.HttpStatus;

/**
 * {@code 403 ACCOUNT_PENDING}: a restaurant owner or driver who is still waiting for approval
 * tried something only approved accounts can do (agreement §2 and §6).
 */
public class AccountPendingException extends ApiException {

    public static final String CODE = "ACCOUNT_PENDING";

    public AccountPendingException() {
        super(HttpStatus.FORBIDDEN, CODE, "Your account is waiting for approval.");
    }
}
