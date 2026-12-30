package com.foodsphere.gateway.common;

import java.time.Instant;
import java.util.List;

/**
 * The body of every error response (agreement §6, API-03): the same six fields as user-service, so
 * the app cannot tell, and need not care, whether the gateway or a service refused the request.
 *
 * @param error   fixed code the frontend can switch on
 * @param message text for people
 * @param details always empty here: the gateway does not check fields
 */
public record ApiError(
        int status,
        String error,
        String message,
        String path,
        Instant timestamp,
        List<Object> details) {
}
