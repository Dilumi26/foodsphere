package com.foodsphere.user.account;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sri Lankan number plates (agreement §4, input rules).
 *
 * <p>People type {@code wp cab 1234}, {@code WP-CAB-1234} or {@code WPCAB1234}; we always store
 * {@code WP CAB-1234}, so the unique constraint catches the same plate typed in different ways.
 */
public final class LicencePlates {

    /**
     * An optional province code, then 2-3 letters or 1-3 digits, then 4 digits. Spaces and
     * hyphens between the parts are optional. Use in {@code @Pattern}.
     */
    public static final String SRI_LANKAN_PLATE =
            "(?i)^(?:(WP|CP|SP|NP|EP|NW|NC|UP|SG)[ -]?)?([A-Z]{2,3}|\\d{1,3})[ -]?(\\d{4})$";

    private static final Pattern PLATE = Pattern.compile(SRI_LANKAN_PLATE);

    private LicencePlates() {
    }

    /**
     * Converts an accepted plate to the stored form, such as {@code WP CAB-1234} or {@code 19-1234}.
     *
     * @throws IllegalArgumentException if the plate does not match {@link #SRI_LANKAN_PLATE};
     *         validation should have rejected it already
     */
    public static String normalise(String plate) {
        Matcher parts = PLATE.matcher(plate == null ? "" : plate.strip());
        if (!parts.matches()) {
            throw new IllegalArgumentException("Not a Sri Lankan number plate");
        }
        String province = parts.group(1) == null ? "" : parts.group(1) + " ";
        return (province + parts.group(2) + "-" + parts.group(3)).toUpperCase(Locale.ROOT);
    }
}
