package com.foodsphere.user.jwt;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.Role;
import java.time.Instant;
import java.util.UUID;

/**
 * What a checked access token says about its caller. Only {@link JwtService#verify} creates one,
 * after the signature, expiry and issuer have been checked, so its contents can be trusted.
 *
 * @param userId    the {@code sub} claim
 * @param role      the {@code role} claim
 * @param status    the {@code status} claim, as it was when the token was created
 * @param tokenId   the {@code jti} claim, a random id for each token
 * @param issuedAt  the {@code iat} claim
 * @param expiresAt the {@code exp} claim
 */
public record VerifiedToken(
        UUID userId, Role role, AccountStatus status, String tokenId, Instant issuedAt, Instant expiresAt) {
}
