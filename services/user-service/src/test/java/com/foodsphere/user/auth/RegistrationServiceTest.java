package com.foodsphere.user.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.ApplicationRepository;
import com.foodsphere.user.account.DriverProfileRepository;
import com.foodsphere.user.account.Role;
import com.foodsphere.user.account.User;
import com.foodsphere.user.account.UserRepository;
import java.sql.SQLException;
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

/** The registration steps, with a fake repository (Mockito) instead of a database. */
@ExtendWith(MockitoExtension.class)
class RegistrationServiceTest {

    private static final String PASSWORD = "kandy2026";

    @Mock
    private UserRepository users;

    @Mock   // owners and drivers are tested in PartnerRegistrationTest
    private ApplicationRepository applications;

    @Mock
    private DriverProfileRepository driverProfiles;

    // A real BCrypt encoder, at the lowest cost so the tests stay fast
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    private RegistrationService service;

    @BeforeEach
    void setUp() {
        service = new RegistrationService(users, applications, driverProfiles, passwordEncoder);
    }

    private static RegisterRequest request(String email, String phone) {
        return new RegisterRequest("  Nimal Perera ", email, phone, PASSWORD);
    }

    /** Makes the fake repository hand back whatever it is asked to save. */
    private void saveReturnsTheUser() {
        when(users.saveAndFlush(any(User.class))).thenAnswer(call -> call.getArgument(0));
    }

    private User savedUser() {
        var captor = ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(captor.capture());
        return captor.getValue();
    }

    @Test
    void savesAnActiveCustomerWithCleanedUpEmailPhoneAndName() {
        saveReturnsTheUser();

        var summary = service.registerCustomer(request("  Nimal@Example.COM ", "0771234567"));

        var user = savedUser();
        assertThat(user.getEmail()).isEqualTo("nimal@example.com");
        assertThat(user.getPhone()).isEqualTo("+94771234567");
        assertThat(user.getFullName()).isEqualTo("Nimal Perera");
        assertThat(user.getRole()).isEqualTo(Role.CUSTOMER);
        assertThat(user.getStatus()).isEqualTo(AccountStatus.ACTIVE);

        assertThat(summary.email()).isEqualTo("nimal@example.com");
        assertThat(summary.phone()).isEqualTo("+94771234567");
        assertThat(summary.role()).isEqualTo(Role.CUSTOMER);
        assertThat(summary.status()).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void storesABcryptHashNotThePassword() {
        saveReturnsTheUser();

        service.registerCustomer(request("nimal@example.com", "0771234567"));

        String hash = savedUser().getPasswordHash();
        assertThat(hash).isNotEqualTo(PASSWORD).doesNotContain(PASSWORD).startsWith("$2a$");
        assertThat(passwordEncoder.matches(PASSWORD, hash)).isTrue();
    }

    @Test
    void checksDuplicatesWithTheCleanedUpValues() {
        saveReturnsTheUser();

        service.registerCustomer(request("Nimal@Example.com", "0771234567"));

        verify(users).existsByEmail("nimal@example.com");
        verify(users).existsByPhone("+94771234567");
    }

    @Test
    void duplicateEmailIsRefusedAndNothingIsSaved() {
        when(users.existsByEmail("nimal@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.registerCustomer(request("nimal@example.com", "0771234567")))
                .isInstanceOf(EmailTakenException.class)
                .hasMessage("An account with this email already exists.");
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void duplicatePhoneIsRefusedAndNothingIsSaved() {
        when(users.existsByPhone("+94771234567")).thenReturn(true);

        // Typed the other way round from the stored number: still the same phone
        assertThatThrownBy(() -> service.registerCustomer(request("nimal@example.com", "+94771234567")))
                .isInstanceOf(PhoneTakenException.class);
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void sameEmailSavedAtTheSameMomentBecomesEmailTaken() {
        when(users.saveAndFlush(any())).thenThrow(uniqueViolation("users_email_key"));

        assertThatThrownBy(() -> service.registerCustomer(request("nimal@example.com", "0771234567")))
                .isInstanceOf(EmailTakenException.class)
                .hasCauseInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void samePhoneSavedAtTheSameMomentBecomesPhoneTaken() {
        when(users.saveAndFlush(any())).thenThrow(uniqueViolation("users_phone_key"));

        assertThatThrownBy(() -> service.registerCustomer(request("nimal@example.com", "0771234567")))
                .isInstanceOf(PhoneTakenException.class);
    }

    @Test
    void anyOtherDatabaseRuleIsNotHidden() {
        var other = uniqueViolation("users_phone_required");
        when(users.saveAndFlush(any())).thenThrow(other);

        assertThatThrownBy(() -> service.registerCustomer(request("nimal@example.com", "0771234567")))
                .isSameAs(other);
    }

    @Test
    void neverLooksUpAnInvalidPhone() {
        // Validation stops this before the service; if it ever slips through, fail loudly
        assertThatThrownBy(() -> service.registerCustomer(request("nimal@example.com", "12345")))
                .isInstanceOf(IllegalArgumentException.class);
        verify(users, never()).existsByPhone(anyString());
    }

    /** What Spring throws when PostgreSQL refuses an INSERT because of the named constraint. */
    private static DataIntegrityViolationException uniqueViolation(String constraint) {
        var hibernate = new ConstraintViolationException(
                "duplicate key value violates unique constraint", new SQLException("23505"), constraint);
        return new DataIntegrityViolationException("could not execute statement", hibernate);
    }
}
