package com.foodsphere.user.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/v1/users/applications/{id}/reject} (agreement §4). The endpoint comes
 * with the role checks of #38 and must take it with {@code @Valid}.
 */
public record RejectRequest(

        @NotBlank(message = "is required")
        @Size(min = 5, max = 500, message = "must be 5 to 500 characters")
        String reason) {

    public RejectRequest {
        reason = reason == null ? null : reason.strip();
    }
}
