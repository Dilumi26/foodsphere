package com.foodsphere.user.account;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;

/**
 * What the API shows about an account (agreement §4, "User summary"): register and
 * {@code GET /users/me}.
 *
 * <p>A separate record instead of the {@link User} entity, so fields such as {@code passwordHash}
 * and {@code version} can never reach a response by accident (CONTRIBUTING: never return entities).
 *
 * @param driverProfile for drivers only; left out of the JSON for everyone else
 */
public record UserSummary(
        UUID id,
        String fullName,
        String email,
        String phone,
        Role role,
        AccountStatus status,
        Instant createdAt,
        @JsonInclude(JsonInclude.Include.NON_NULL) DriverDetails driverProfile) {

    public static UserSummary from(User user) {
        return from(user, null);
    }

    /** @param profile the driver's vehicle, or null for any other role */
    public static UserSummary from(User user, DriverProfile profile) {
        return new UserSummary(user.getId(), user.getFullName(), user.getEmail(), user.getPhone(),
                user.getRole(), user.getStatus(), user.getCreatedAt(),
                profile == null ? null : DriverDetails.from(profile));
    }
}
