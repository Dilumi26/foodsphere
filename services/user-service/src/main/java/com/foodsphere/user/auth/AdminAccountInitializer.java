package com.foodsphere.user.auth;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.PhoneNumbers;
import com.foodsphere.user.account.Role;
import com.foodsphere.user.account.User;
import com.foodsphere.user.account.UserRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates the first admin account when user-service starts (issue #45, FR-USR-08), so no password
 * hash ever has to be written into Git.
 *
 * <p>Runs once after start-up, so after Flyway has created the tables. It never changes an admin
 * that already exists. Settings that are only half filled in, or that break the sign-up rules,
 * stop start-up with a message naming the variable, never its value.
 */
@Component
@EnableConfigurationProperties(AdminProperties.class)
public class AdminAccountInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminAccountInitializer.class);

    static final String ADMIN_NAME = "Admin";

    /** RegisterRequest field → the environment variable that fills it, for error messages. */
    private static final Map<String, String> VARIABLE_FOR_FIELD = Map.of(
            "email", "ADMIN_EMAIL", "password", "ADMIN_PASSWORD", "phone", "ADMIN_PHONE");

    private final AdminProperties admin;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Validator validator;

    public AdminAccountInitializer(AdminProperties admin, UserRepository users,
                                   PasswordEncoder passwordEncoder, Validator validator) {
        this.admin = admin;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.validator = validator;
    }

    @Override
    public void run(ApplicationArguments args) {
        createFirstAdmin();
    }

    void createFirstAdmin() {
        // 1. Nothing set: normal for tests, CI and laptops that need no admin
        if (admin.isEmpty()) {
            log.warn("ADMIN_EMAIL, ADMIN_PASSWORD and ADMIN_PHONE are not set: no admin account created");
            return;
        }
        // 2. Half set: a typo in .env, better to stop than to start without the admin you expect
        if (!admin.isComplete()) {
            throw new IllegalStateException("Set all three of ADMIN_EMAIL, ADMIN_PASSWORD and ADMIN_PHONE"
                    + " in .env, or none of them. Missing: " + String.join(", ", missing()));
        }
        // 3. Already there: never overwrite or reset an existing admin
        if (users.existsByRole(Role.ADMIN)) {
            log.info("Admin exists, skipping");
            return;
        }
        // 4. The very same rules as sign-up (#33): check it as if the admin had registered
        checkSignUpRules(new RegisterRequest(ADMIN_NAME, admin.email(), admin.phone(), admin.password()));

        String email = admin.email().toLowerCase(Locale.ROOT);
        String phone = PhoneNumbers.normalise(admin.phone());
        if (users.existsByEmail(email)) {
            throw new IllegalStateException("ADMIN_EMAIL is already used by another account. "
                    + "Choose a different email for the admin.");
        }
        if (users.existsByPhone(phone)) {
            throw new IllegalStateException("ADMIN_PHONE is already used by another account. "
                    + "Choose a different phone number for the admin.");
        }

        // 5. Create it: only the BCrypt hash is stored
        try {
            users.saveAndFlush(new User(email, phone, passwordEncoder.encode(admin.password()),
                    ADMIN_NAME, Role.ADMIN, AccountStatus.ACTIVE));
        } catch (DataIntegrityViolationException ex) {
            // Two copies of user-service starting at once (Phase 8): the other one won
            if (users.existsByRole(Role.ADMIN)) {
                log.info("Admin exists, skipping");
                return;
            }
            throw ex;
        }
        log.info("Admin account created for {}", email);
    }

    private void checkSignUpRules(RegisterRequest request) {
        List<String> problems = new ArrayList<>();
        for (ConstraintViolation<RegisterRequest> violation : validator.validate(request)) {
            String field = violation.getPropertyPath().toString();
            // Only the variable name and the rule: never the value, which may be the password
            problems.add(VARIABLE_FOR_FIELD.getOrDefault(field, field) + " " + violation.getMessage());
        }
        if (!problems.isEmpty()) {
            problems.sort(null);
            throw new IllegalStateException("The admin settings in .env break the sign-up rules: "
                    + String.join("; ", problems));
        }
    }

    private List<String> missing() {
        List<String> names = new ArrayList<>();
        if (admin.email().isEmpty()) {
            names.add("ADMIN_EMAIL");
        }
        if (admin.password().isEmpty()) {
            names.add("ADMIN_PASSWORD");
        }
        if (admin.phone().isEmpty()) {
            names.add("ADMIN_PHONE");
        }
        return names;
    }
}
