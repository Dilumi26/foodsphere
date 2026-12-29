package com.foodsphere.user.auth;

import com.foodsphere.user.account.PhoneNumbers;
import com.foodsphere.user.common.ValidPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/v1/auth/register/restaurant-owner}: the {@link RegisterRequest} fields,
 * with the same rules, plus the restaurant's name. A record cannot extend another one, so the
 * shared fields are written out again.
 */
public record RegisterOwnerRequest(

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

        @ValidPassword
        String password,

        @NotBlank(message = "is required")
        @Size(min = 2, max = 120, message = "must be 2 to 120 characters")
        String restaurantName) {

    public RegisterOwnerRequest {
        fullName = strip(fullName);
        email = strip(email);
        phone = strip(phone);
        restaurantName = strip(restaurantName);
    }

    private static String strip(String value) {
        return value == null ? null : value.strip();
    }

    /** Never print the password, even in a log line or a failed test. */
    @Override
    public String toString() {
        return "RegisterOwnerRequest[fullName=" + fullName + ", email=" + email + ", phone=" + phone
                + ", password=****, restaurantName=" + restaurantName + "]";
    }
}
