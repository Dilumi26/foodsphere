package com.foodsphere.user.common;

import com.foodsphere.user.auth.AccountSuspendedException;
import org.springframework.security.core.Authentication;

/**
 * Which {@code 403} a signed-in user gets when they may not do something (agreement §2 and §6).
 * Used by the security filters and by {@link GlobalExceptionHandler}, so both give the same answer.
 */
final class SecurityErrors {

    private SecurityErrors() {
    }

    /**
     * {@code ACCOUNT_PENDING} for an account still waiting for approval or rejected,
     * {@code ACCOUNT_SUSPENDED} for a suspended one, and {@code ACCESS_DENIED} otherwise.
     */
    static ApiException deniedFor(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof CurrentUser user) {
            return switch (user.status()) {
                case PENDING_APPROVAL, REJECTED -> new AccountPendingException();
                case SUSPENDED -> new AccountSuspendedException();
                case ACTIVE, DELETED -> new ForbiddenException();
            };
        }
        return new ForbiddenException();
    }
}
