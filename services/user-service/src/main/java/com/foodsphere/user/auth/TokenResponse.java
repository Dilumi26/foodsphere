package com.foodsphere.user.auth;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.Role;
import com.foodsphere.user.account.User;
import com.foodsphere.user.jwt.AccessToken;
import com.foodsphere.user.token.IssuedRefreshToken;
import java.util.UUID;

/**
 * Token response of login and refresh (agreement §4):
 *
 * <pre>{@code
 * { "accessToken": "eyJ...", "tokenType": "Bearer", "expiresIn": 900, "refreshToken": "q8V3...",
 *   "user": { "id": "3f6c...", "fullName": "Nimal Perera", "role": "CUSTOMER", "status": "ACTIVE" } }
 * }</pre>
 *
 * @param expiresIn seconds until the access token expires, so the app knows when to refresh
 */
public record TokenResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        String refreshToken,
        SignedInUser user) {

    static final String BEARER = "Bearer";

    /** Just enough for the app to greet the user and pick the right screens. */
    public record SignedInUser(UUID id, String fullName, Role role, AccountStatus status) {
    }

    public static TokenResponse of(AccessToken accessToken, IssuedRefreshToken refreshToken, User user) {
        return new TokenResponse(accessToken.value(), BEARER, accessToken.expiresInSeconds(),
                refreshToken.value(),
                new SignedInUser(user.getId(), user.getFullName(), user.getRole(), user.getStatus()));
    }

    /** Never print the tokens. */
    @Override
    public String toString() {
        return "TokenResponse[accessToken=****, tokenType=" + tokenType + ", expiresIn=" + expiresIn
                + ", refreshToken=****, user=" + user + "]";
    }
}
