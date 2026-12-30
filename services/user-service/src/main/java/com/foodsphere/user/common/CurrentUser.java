package com.foodsphere.user.common;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.Role;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * Who is calling, taken only from a verified access token (agreement §5, NFR-SEC-03): never from
 * a header or body the client could fill in. A controller gets it with
 * {@code @AuthenticationPrincipal CurrentUser me}.
 *
 * <p>The status is the one in the token, so it can be up to 15 minutes old: an approved driver
 * gets the new status with the next refresh.
 *
 * @param id     the {@code sub} claim
 * @param role   the {@code role} claim
 * @param status the {@code status} claim
 */
public record CurrentUser(UUID id, Role role, AccountStatus status) {

    /** Given only to ACTIVE accounts; every endpoint needs it unless the security rules say otherwise. */
    public static final String ACCOUNT_ACTIVE = "ACCOUNT_ACTIVE";

    /**
     * What Spring Security checks: the role as {@code ROLE_ADMIN} and so on, which
     * {@code hasRole('ADMIN')} looks for, and {@link #ACCOUNT_ACTIVE} for an active account.
     */
    public List<GrantedAuthority> authorities() {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + role.name()));
        if (status == AccountStatus.ACTIVE) {
            authorities.add(new SimpleGrantedAuthority(ACCOUNT_ACTIVE));
        }
        return authorities;
    }
}
