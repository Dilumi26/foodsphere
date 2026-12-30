package com.foodsphere.user.application;

import com.foodsphere.user.account.Application;
import com.foodsphere.user.account.ApplicationStatus;
import com.foodsphere.user.account.ApplicationType;
import com.foodsphere.user.account.UserSummary;
import java.time.Instant;
import java.util.UUID;

/**
 * What an admin sees about one application (agreement §4): the application itself and who sent it,
 * with the vehicle for drivers, so the admin can decide without opening anything else.
 *
 * @param restaurantName restaurant-owner applications only, otherwise null
 * @param reason         rejected applications only, otherwise null
 * @param reviewedBy     the admin's user id; null while {@code PENDING}
 * @param reviewedAt     null while {@code PENDING}
 */
public record ApplicationSummary(
        UUID id,
        ApplicationType type,
        ApplicationStatus status,
        String restaurantName,
        String reason,
        Instant submittedAt,
        UUID reviewedBy,
        Instant reviewedAt,
        UserSummary applicant) {

    static ApplicationSummary from(Application application, UserSummary applicant) {
        return new ApplicationSummary(application.getId(), application.getType(), application.getStatus(),
                application.getRestaurantName(), application.getReason(), application.getSubmittedAt(),
                application.getReviewedBy(), application.getReviewedAt(), applicant);
    }
}
