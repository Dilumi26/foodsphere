package com.foodsphere.user.auth;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.PhoneNumbers;
import com.foodsphere.user.account.Role;
import com.foodsphere.user.account.User;
import com.foodsphere.user.account.UserRepository;
import com.foodsphere.user.account.UserSummary;
import java.util.Locale;
import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Creates customer accounts (FR-USR-01, 04, 05). */
@Service
public class RegistrationService {

    private static final Logger log = LoggerFactory.getLogger(RegistrationService.class);

    /** Names PostgreSQL gave the UNIQUE columns of {@code users} in V1. */
    static final String EMAIL_UNIQUE_CONSTRAINT = "users_email_key";
    static final String PHONE_UNIQUE_CONSTRAINT = "users_phone_key";

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public RegistrationService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Registers a customer: active straight away, no approval needed (agreement §2).
     *
     * @throws EmailTakenException if another account uses the email
     * @throws PhoneTakenException if another account uses the phone number
     */
    @Transactional
    public UserSummary registerCustomer(RegisterRequest request) {
        // 1. Clean up, so "Nimal@Example.com" and "nimal@example.com" count as the same email,
        //    and 0771234567 and +94771234567 as the same phone
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        String phone = PhoneNumbers.normalise(request.phone());

        // 2. Duplicates: checked first so the usual case gets a clear answer
        if (users.existsByEmail(email)) {
            throw new EmailTakenException();
        }
        if (users.existsByPhone(phone)) {
            throw new PhoneTakenException();
        }

        // 3. Store only the BCrypt hash, never the password itself
        var user = new User(email, phone, passwordEncoder.encode(request.password()),
                request.fullName().strip(), Role.CUSTOMER, AccountStatus.ACTIVE);

        // 4. saveAndFlush sends the INSERT now, inside this try, instead of at commit
        User saved;
        try {
            saved = users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw duplicateFrom(ex);
        }

        // Only the id: email and phone are personal data and stay out of the logs
        log.info("Registered customer {}", saved.getId());
        return UserSummary.from(saved);
    }

    /**
     * Two sign-ups with the same email at the same moment both pass step 2; the database's unique
     * rule then stops the second INSERT. Turn that into the same 409 as step 2, not a 500.
     */
    private static RuntimeException duplicateFrom(DataIntegrityViolationException ex) {
        String constraint = ex.getCause() instanceof ConstraintViolationException violation
                ? violation.getConstraintName()
                : null;
        if (EMAIL_UNIQUE_CONSTRAINT.equals(constraint)) {
            return new EmailTakenException(ex);
        }
        if (PHONE_UNIQUE_CONSTRAINT.equals(constraint)) {
            return new PhoneTakenException(ex);
        }
        return ex; // some other rule broke: a real bug, let it surface
    }
}
