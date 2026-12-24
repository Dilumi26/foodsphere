package com.foodsphere.user.auth;

import com.foodsphere.user.account.PhoneNumbers;
import com.foodsphere.user.common.MaxUtf8Bytes;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/v1/auth/register}, with the input rules from agreement §4 (NFR-SEC-05).
 *
 * <p>The compact constructor trims spaces from name, email and phone before the rules are
 * checked, so {@code " nimal@example.com "} is accepted. The password is kept exactly as typed:
 * spaces can be part of it.
 */
public record RegisterRequest(

        @NotBlank(message = "is required")
        @Size(min = 2, max = 100, message = "must be 2 to 100 characters")
        String fullName,

        @NotBlank(message = "is required")
        @Email(message = "must be a valid email address")
        @Size(max = 254, message = "must be at most 254 characters")
        String email,

        @NotBlank(message = "is required")
        @Pattern(regexp = PhoneNumbers.SRI_LANKAN_MOBILE, message = "must be a Sri Lankan mobile number")
        String phone,

        @NotNull(message = "is required")
        @Size(min = 8, max = 72, message = "must be 8 to 72 characters")
        @MaxUtf8Bytes(value = 72, message = "is too long: use fewer non-English characters")
        @Pattern(regexp = "(?s)(?=.*\\p{L})(?=.*\\d).*",
                message = "must contain at least one letter and one digit")
        String password) {

    public RegisterRequest {
        fullName = strip(fullName);
        email = strip(email);
        phone = strip(phone);
    }

    private static String strip(String value) {
        return value == null ? null : value.strip();
    }

    /** Never print the password, even in a log line or a failed test. */
    @Override
    public String toString() {
        return "RegisterRequest[fullName=" + fullName + ", email=" + email + ", phone=" + phone
                + ", password=****]";
    }
}
