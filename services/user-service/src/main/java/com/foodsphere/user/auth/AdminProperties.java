package com.foodsphere.user.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The first admin account, from {@code foodsphere.admin} in application.yml, which reads
 * {@code ADMIN_EMAIL}, {@code ADMIN_PASSWORD} and {@code ADMIN_PHONE} from the environment
 * (issue #45). All three empty means "no admin to create".
 */
@ConfigurationProperties("foodsphere.admin")
public record AdminProperties(String email, String password, String phone) {

    public AdminProperties {
        email = blankToEmpty(email);
        password = password == null ? "" : password;   // kept exactly as typed, spaces included
        phone = blankToEmpty(phone);
    }

    private static String blankToEmpty(String value) {
        return value == null ? "" : value.strip();
    }

    /** True when none of the three is set: tests, CI, or a laptop that needs no admin. */
    boolean isEmpty() {
        return email.isEmpty() && password.isEmpty() && phone.isEmpty();
    }

    /** True when all three are set. Anything between is a mistake in {@code .env}. */
    boolean isComplete() {
        return !email.isEmpty() && !password.isEmpty() && !phone.isEmpty();
    }

    /** Never print the password, even in a log line or a failed test. */
    @Override
    public String toString() {
        return "AdminProperties[email=" + email + ", password=****, phone=" + phone + "]";
    }
}
