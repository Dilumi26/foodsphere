package com.foodsphere.user.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.Application;
import com.foodsphere.user.account.ApplicationRepository;
import com.foodsphere.user.account.ApplicationStatus;
import com.foodsphere.user.account.ApplicationType;
import com.foodsphere.user.account.DriverProfile;
import com.foodsphere.user.account.DriverProfileRepository;
import com.foodsphere.user.account.Role;
import com.foodsphere.user.account.User;
import com.foodsphere.user.account.UserRepository;
import com.foodsphere.user.account.VehicleType;
import java.sql.SQLException;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

/** Restaurant-owner and driver registration, with fake repositories (Mockito). */
@ExtendWith(MockitoExtension.class)
class PartnerRegistrationTest {

    private static final String PASSWORD = "kandy2026";
    private static final UUID USER_ID = UUID.fromString("3f6c0b9e-2d1a-4c55-9a51-6b1c2f7e8a10");

    @Mock
    private UserRepository users;
    @Mock
    private ApplicationRepository applications;
    @Mock
    private DriverProfileRepository driverProfiles;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private RegistrationService service;

    @BeforeEach
    void setUp() {
        service = new RegistrationService(users, applications, driverProfiles, passwordEncoder);
    }

    private static RegisterOwnerRequest owner() {
        return new RegisterOwnerRequest("Kamala Silva", "Kamala@Example.com", "0771234567", PASSWORD,
                "  Kandy Kitchen ");
    }

    private static RegisterDriverRequest driver(String vehicle, String plate, String licenceNumber) {
        return new RegisterDriverRequest("Sunil Fernando", "sunil@example.com", "0777654321", PASSWORD,
                vehicle, plate, licenceNumber);
    }

    /** Like the real repository: gives the saved user an id. */
    private void savingAUserGivesItAnId() {
        when(users.saveAndFlush(any(User.class))).thenAnswer(call -> {
            User user = call.getArgument(0);
            ReflectionTestUtils.setField(user, "id", USER_ID);
            return user;
        });
    }

    private User savedUser() {
        var captor = ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(captor.capture());
        return captor.getValue();
    }

    private Application savedApplication() {
        var captor = ArgumentCaptor.forClass(Application.class);
        verify(applications).save(captor.capture());
        return captor.getValue();
    }

    private DriverProfile savedProfile() {
        var captor = ArgumentCaptor.forClass(DriverProfile.class);
        verify(driverProfiles).saveAndFlush(captor.capture());
        return captor.getValue();
    }

    @Test
    void ownerGetsAPendingAccountAndAPendingApplication() {
        savingAUserGivesItAnId();

        var summary = service.registerRestaurantOwner(owner());

        var user = savedUser();
        assertThat(user.getEmail()).isEqualTo("kamala@example.com");
        assertThat(user.getPhone()).isEqualTo("+94771234567");
        assertThat(user.getRole()).isEqualTo(Role.RESTAURANT_OWNER);
        assertThat(user.getStatus()).isEqualTo(AccountStatus.PENDING_APPROVAL);
        assertThat(passwordEncoder.matches(PASSWORD, user.getPasswordHash())).isTrue();

        var application = savedApplication();
        assertThat(application.getUserId()).isEqualTo(USER_ID);
        assertThat(application.getType()).isEqualTo(ApplicationType.RESTAURANT_OWNER);
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.PENDING);
        assertThat(application.getRestaurantName()).isEqualTo("Kandy Kitchen");

        assertThat(summary.status()).isEqualTo(AccountStatus.PENDING_APPROVAL);
        assertThat(summary.driverProfile()).isNull();
        verifyNoInteractions(driverProfiles);
    }

    @Test
    void driverGetsAPendingAccountAnApplicationAndAProfile() {
        savingAUserGivesItAnId();

        var summary = service.registerDriver(driver("THREE_WHEELER", "wp cab 1234", "b1234567"));

        assertThat(savedUser().getRole()).isEqualTo(Role.DRIVER);
        assertThat(savedUser().getStatus()).isEqualTo(AccountStatus.PENDING_APPROVAL);

        var profile = savedProfile();
        assertThat(profile.getUserId()).isEqualTo(USER_ID);
        assertThat(profile.getVehicleType()).isEqualTo(VehicleType.THREE_WHEELER);
        assertThat(profile.getLicencePlate()).isEqualTo("WP CAB-1234");
        assertThat(profile.getLicenceNumber()).isEqualTo("B1234567");

        assertThat(savedApplication().getType()).isEqualTo(ApplicationType.DRIVER);
        assertThat(savedApplication().getUserId()).isEqualTo(USER_ID);
        assertThat(summary.driverProfile().licencePlate()).isEqualTo("WP CAB-1234");
    }

    @Test
    void bicycleRiderNeedsNoPlateOrLicence() {
        savingAUserGivesItAnId();

        service.registerDriver(driver("BICYCLE", null, null));

        assertThat(savedProfile().getVehicleType()).isEqualTo(VehicleType.BICYCLE);
        assertThat(savedProfile().getLicencePlate()).isNull();
        assertThat(savedProfile().getLicenceNumber()).isNull();
    }

    @Test
    void duplicatePlateIsFoundHoweverItIsTyped() {
        savingAUserGivesItAnId();
        when(driverProfiles.existsByLicencePlate("WP CAB-1234")).thenReturn(true);

        assertThatThrownBy(() -> service.registerDriver(driver("CAR", "wpcab1234", "B1234567")))
                .isInstanceOf(LicencePlateTakenException.class);
        verify(driverProfiles, never()).saveAndFlush(any());
        verifyNoInteractions(applications);
    }

    @Test
    void duplicateLicenceNumberIsFoundInAnyLetterCase() {
        savingAUserGivesItAnId();
        when(driverProfiles.existsByLicenceNumber("B1234567")).thenReturn(true);

        assertThatThrownBy(() -> service.registerDriver(driver("CAR", "WP CAB-1234", "b1234567")))
                .isInstanceOf(LicenceNumberTakenException.class);
        verify(driverProfiles, never()).saveAndFlush(any());
    }

    @Test
    void duplicateEmailStopsOwnersAndDriversToo() {
        when(users.existsByEmail(any())).thenReturn(true);

        assertThatThrownBy(() -> service.registerRestaurantOwner(owner()))
                .isInstanceOf(EmailTakenException.class);
        assertThatThrownBy(() -> service.registerDriver(driver("CAR", "WP CAB-1234", "B1234567")))
                .isInstanceOf(EmailTakenException.class);
        verifyNoInteractions(applications, driverProfiles);
    }

    @Test
    void sameLicenceNumberSavedAtTheSameMomentBecomesLicenceNumberTaken() {
        savingAUserGivesItAnId();
        when(driverProfiles.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("insert failed",
                new ConstraintViolationException("duplicate key", new SQLException("23505"),
                        RegistrationService.LICENCE_NUMBER_UNIQUE_CONSTRAINT)));

        assertThatThrownBy(() -> service.registerDriver(driver("CAR", "WP CAB-1234", "B1234567")))
                .isInstanceOf(LicenceNumberTakenException.class);
    }

    @Test
    void passwordsAndLicenceNumbersAreNeverPrinted() {
        assertThat(owner().toString()).doesNotContain(PASSWORD);
        assertThat(driver("CAR", "WP CAB-1234", "B1234567").toString())
                .doesNotContain(PASSWORD).doesNotContain("B1234567");
    }
}
