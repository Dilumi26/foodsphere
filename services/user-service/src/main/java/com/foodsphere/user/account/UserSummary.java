package com.foodsphere.user.account;

import java.time.Instant;
import java.util.UUID;

/**
 * What the API shows about an account (agreement §4, "User summary"): register and
 * {@code GET /users/me}.
 *
 * <p>A separate record instead of the {@link User} entity, so fields such as {@code passwordHash}
 * and {@code version} can never reach a response by accident (CONTRIBUTING: never return entities).
 */
public record UserSummary(
        UUID id,
        String fullName,
        String email,
        String phone,
        Role role,
        AccountStatus status,
        Instant createdAt) {

    public static UserSummary from(User user) {
        return new UserSummary(user.getId(), user.getFullName(), user.getEmail(), user.getPhone(),
                user.getRole(), user.getStatus(), user.getCreatedAt());
    }
}
