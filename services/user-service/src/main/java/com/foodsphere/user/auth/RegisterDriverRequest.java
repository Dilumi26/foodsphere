package com.foodsphere.user.auth;

import com.foodsphere.user.account.LicencePlates;
import com.foodsphere.user.account.PhoneNumbers;
import com.foodsphere.user.common.ValidPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/v1/auth/register/driver}: the {@link RegisterRequest} fields, with the
 * same rules, plus the vehicle. The plate and licence number may be left out for a bicycle only
 * ({@link LicenceUnlessBicycle}).
 *
 * <p>{@code vehicleType} is text, not the enum: an unknown value then gives a normal error on
 * that field instead of "the body is not valid JSON".
 */
@LicenceUnlessBicycle
public record RegisterDriverRequest(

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
        @Pattern(regexp = "MOTORBIKE|THREE_WHEELER|BICYCLE|CAR",
                message = "must be MOTORBIKE, THREE_WHEELER, BICYCLE or CAR")
        String vehicleType,

        @Pattern(regexp = LicencePlates.SRI_LANKAN_PLATE, message = "must be a Sri Lankan number plate")
        String licencePlate,

        @Pattern(regexp = "[A-Za-z0-9]{5,20}", message = "must be 5 to 20 letters and digits")
        String licenceNumber) {

    public RegisterDriverRequest {
        fullName = strip(fullName);
        email = strip(email);
        phone = strip(phone);
        vehicleType = strip(vehicleType);
        licencePlate = blankToNull(licencePlate);
        licenceNumber = blankToNull(licenceNumber);
    }

    private static String strip(String value) {
        return value == null ? null : value.strip();
    }

    /** A form sends "" for a box left empty: treat it as missing. */
    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    /** Never print the password or the licence number, even in a log line or a failed test. */
    @Override
    public String toString() {
        return "RegisterDriverRequest[fullName=" + fullName + ", email=" + email + ", phone=" + phone
                + ", password=****, vehicleType=" + vehicleType + ", licencePlate=" + licencePlate
                + ", licenceNumber=****]";
    }
}
