package com.foodsphere.user.auth;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.Application;
import com.foodsphere.user.account.ApplicationRepository;
import com.foodsphere.user.account.ApplicationType;
import com.foodsphere.user.account.DriverProfile;
import com.foodsphere.user.account.DriverProfileRepository;
import com.foodsphere.user.account.LicencePlates;
import com.foodsphere.user.account.PhoneNumbers;
import com.foodsphere.user.account.Role;
import com.foodsphere.user.account.User;
import com.foodsphere.user.account.UserRepository;
import com.foodsphere.user.account.UserSummary;
import com.foodsphere.user.account.VehicleType;
import java.util.Locale;
import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates accounts: customers (FR-USR-01, 04, 05), and restaurant owners and drivers, who also
 * get an application for an admin to review (FR-USR-02, 03).
 */
@Service
public class RegistrationService {

    private static final Logger log = LoggerFactory.getLogger(RegistrationService.class);

    /** Names PostgreSQL gave the UNIQUE columns in V1. */
    static final String EMAIL_UNIQUE_CONSTRAINT = "users_email_key";
    static final String PHONE_UNIQUE_CONSTRAINT = "users_phone_key";
    static final String PLATE_UNIQUE_CONSTRAINT = "driver_profiles_licence_plate_key";
    static final String LICENCE_NUMBER_UNIQUE_CONSTRAINT = "driver_profiles_licence_number_key";

    private final UserRepository users;
    private final ApplicationRepository applications;
    private final DriverProfileRepository driverProfiles;
    private final PasswordEncoder passwordEncoder;

    public RegistrationService(UserRepository users, ApplicationRepository applications,
                               DriverProfileRepository driverProfiles, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.applications = applications;
        this.driverProfiles = driverProfiles;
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
        User saved = createAccount(request.fullName(), request.email(), request.phone(),
                request.password(), Role.CUSTOMER, AccountStatus.ACTIVE);

        // Only the id: email and phone are personal data and stay out of the logs
        log.info("Registered customer {}", saved.getId());
        return UserSummary.from(saved);
    }

    /**
     * Registers a restaurant owner, who waits for approval. The account and the application are
     * saved in one transaction: both or neither.
     *
     * @throws EmailTakenException if another account uses the email
     * @throws PhoneTakenException if another account uses the phone number
     */
    @Transactional
    public UserSummary registerRestaurantOwner(RegisterOwnerRequest request) {
        User saved = createAccount(request.fullName(), request.email(), request.phone(),
                request.password(), Role.RESTAURANT_OWNER, AccountStatus.PENDING_APPROVAL);
        applications.save(new Application(saved.getId(), ApplicationType.RESTAURANT_OWNER,
                request.restaurantName()));

        log.info("Restaurant owner {} applied", saved.getId());
        return UserSummary.from(saved);
    }

    /**
     * Registers a driver, who waits for approval. The account, the application and the vehicle
     * are saved in one transaction: all or nothing.
     *
     * @throws EmailTakenException         if another account uses the email
     * @throws PhoneTakenException         if another account uses the phone number
     * @throws LicencePlateTakenException  if another driver uses the licence plate
     * @throws LicenceNumberTakenException if another driver uses the licence number
     */
    @Transactional
    public UserSummary registerDriver(RegisterDriverRequest request) {
        // Both may be missing for a bicycle; validation has checked that
        String plate = request.licencePlate() == null
                ? null : LicencePlates.normalise(request.licencePlate());
        String licenceNumber = request.licenceNumber() == null
                ? null : request.licenceNumber().toUpperCase(Locale.ROOT);

        User saved = createAccount(request.fullName(), request.email(), request.phone(),
                request.password(), Role.DRIVER, AccountStatus.PENDING_APPROVAL);

        // A duplicate from here on rolls the new account back too
        if (plate != null && driverProfiles.existsByLicencePlate(plate)) {
            throw new LicencePlateTakenException();
        }
        if (licenceNumber != null && driverProfiles.existsByLicenceNumber(licenceNumber)) {
            throw new LicenceNumberTakenException();
        }
        var profile = new DriverProfile(saved.getId(), VehicleType.valueOf(request.vehicleType()),
                plate, licenceNumber);
        try {
            driverProfiles.saveAndFlush(profile);
        } catch (DataIntegrityViolationException ex) {
            throw duplicateFrom(ex);
        }
        applications.save(new Application(saved.getId(), ApplicationType.DRIVER, null));

        log.info("Driver {} applied", saved.getId());
        return UserSummary.from(saved, profile);
    }

    /** The steps every registration shares. Runs inside the caller's transaction. */
    private User createAccount(String fullName, String rawEmail, String rawPhone, String password,
                               Role role, AccountStatus status) {
        // 1. Clean up, so "Nimal@Example.com" and "nimal@example.com" count as the same email,
        //    and 0771234567 and +94771234567 as the same phone
        String email = rawEmail.strip().toLowerCase(Locale.ROOT);
        String phone = PhoneNumbers.normalise(rawPhone);

        // 2. Duplicates: checked first so the usual case gets a clear answer
        if (users.existsByEmail(email)) {
            throw new EmailTakenException();
        }
        if (users.existsByPhone(phone)) {
            throw new PhoneTakenException();
        }

        // 3. Store only the BCrypt hash, never the password itself
        var user = new User(email, phone, passwordEncoder.encode(password), fullName.strip(), role, status);

        // 4. saveAndFlush sends the INSERT now, inside this try, instead of at commit
        try {
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw duplicateFrom(ex);
        }
    }

    /**
     * Two sign-ups with the same email at the same moment both pass the checks; the database's
     * unique rule then stops the second INSERT. Turn that into the same 409, not a 500.
     */
    private static RuntimeException duplicateFrom(DataIntegrityViolationException ex) {
        String constraint = ex.getCause() instanceof ConstraintViolationException violation
                ? violation.getConstraintName()
                : null;
        return switch (constraint) {
            case EMAIL_UNIQUE_CONSTRAINT -> new EmailTakenException(ex);
            case PHONE_UNIQUE_CONSTRAINT -> new PhoneTakenException(ex);
            case PLATE_UNIQUE_CONSTRAINT -> new LicencePlateTakenException(ex);
            case LICENCE_NUMBER_UNIQUE_CONSTRAINT -> new LicenceNumberTakenException(ex);
            case null, default -> ex; // some other rule broke: a real bug, let it surface
        };
    }
}
