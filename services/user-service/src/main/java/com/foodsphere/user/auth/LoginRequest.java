package com.foodsphere.user.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/v1/auth/login}.
 *
 * <p>Only "is it there" rules: the registration password rules are not repeated, so a failed
 * sign-in says nothing about what a valid password looks like. A wrong password of any shape is
 * simply {@code 401 INVALID_CREDENTIALS}.
 */
public record LoginRequest(

        @NotBlank(message = "is required")
        @Size(max = 254, message = "must be at most 254 characters")
        String email,

        @NotNull(message = "is required")
        @Size(min = 1, message = "is required")
        String password) {

    public LoginRequest {
        email = email == null ? null : email.strip();
    }

    /** Never print the password, even in a log line or a failed test. */
    @Override
    public String toString() {
        return "LoginRequest[email=" + email + ", password=****]";
    }
}
