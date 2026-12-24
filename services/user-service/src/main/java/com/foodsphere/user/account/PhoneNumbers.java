package com.foodsphere.user.account;

/**
 * Sri Lankan mobile numbers (agreement §4, input rules).
 *
 * <p>People type {@code 0771234567} or {@code +94771234567}; we always store the second form, so
 * the unique constraint on {@code users.phone} catches the same number typed both ways.
 */
public final class PhoneNumbers {

    /** {@code 07} + 8 digits, or {@code +947} + 8 digits. Use in {@code @Pattern}. */
    public static final String SRI_LANKAN_MOBILE = "^(07\\d{8}|\\+947\\d{8})$";

    private static final String COUNTRY_CODE = "+94";

    private PhoneNumbers() {
    }

    /**
     * Converts an accepted number to {@code +94XXXXXXXXX}.
     *
     * @throws IllegalArgumentException if the number does not match {@link #SRI_LANKAN_MOBILE};
     *         validation should have rejected it already
     */
    public static String normalise(String phone) {
        String trimmed = phone == null ? "" : phone.strip();
        if (!trimmed.matches(SRI_LANKAN_MOBILE)) {
            throw new IllegalArgumentException("Not a Sri Lankan mobile number");
        }
        return trimmed.startsWith("0") ? COUNTRY_CODE + trimmed.substring(1) : trimmed;
    }
}
