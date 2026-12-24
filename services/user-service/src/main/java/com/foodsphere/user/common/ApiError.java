package com.foodsphere.user.common;

import java.time.Instant;
import java.util.List;

/**
 * The body of every error response (agreement §6, API-03).
 *
 * <pre>{@code
 * { "status": 409, "error": "EMAIL_TAKEN", "message": "An account with this email already exists.",
 *   "path": "/api/v1/auth/register", "timestamp": "2026-12-21T09:30:00Z", "details": [] }
 * }</pre>
 *
 * @param error   fixed code the frontend can switch on
 * @param message text for people
 * @param details one entry per invalid field for {@code VALIDATION_FAILED}; empty otherwise
 */
public record ApiError(
        int status,
        String error,
        String message,
        String path,
        Instant timestamp,
        List<FieldDetail> details) {

    public ApiError {
        details = details == null ? List.of() : List.copyOf(details);
    }

    /** One invalid field, such as {@code {"field": "phone", "message": "must be a Sri Lankan mobile number"}}. */
    public record FieldDetail(String field, String message) {
    }
}
