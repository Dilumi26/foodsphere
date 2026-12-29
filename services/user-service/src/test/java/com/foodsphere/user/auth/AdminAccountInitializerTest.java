package com.foodsphere.user.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.Role;
import com.foodsphere.user.account.User;
import com.foodsphere.user.account.UserRepository;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Every start-up case, with a fake repository (Mockito) and the real sign-up rules. */
@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class AdminAccountInitializerTest {

    private static final String PASSWORD = "Kandy-Admin-2026";

    private static final jakarta.validation.ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();

    @AfterAll
    static void closeValidators() {
        VALIDATORS.close();
    }

    @Mock
    private UserRepository users;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private final Validator validator = VALIDATORS.getValidator();

    private AdminAccountInitializer initializer(String email, String password, String phone) {
        return new AdminAccountInitializer(new AdminProperties(email, password, phone), users,
                passwordEncoder, validator);
    }

    private AdminAccountInitializer complete() {
        return initializer("admin@example.com", PASSWORD, "0770000000");
    }

    private User saved() {
        var captor = ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(captor.capture());
        return captor.getValue();
    }

    @Test
    void createsAnActiveAdminWhenNoneExists(CapturedOutput output) {
        complete().createFirstAdmin();

        var admin = saved();
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(admin.getFullName()).isEqualTo("Admin");
        assertThat(admin.getEmail()).isEqualTo("admin@example.com");
        assertThat(admin.getPhone()).isEqualTo("+94770000000");
        assertThat(output).contains("Admin account created for admin@example.com");
    }

    @Test
    void storesOnlyABcryptHashAndNeverLogsThePassword(CapturedOutput output) {
        complete().createFirstAdmin();

        String hash = saved().getPasswordHash();
        assertThat(hash).startsWith("$2a$").doesNotContain(PASSWORD);
        assertThat(passwordEncoder.matches(PASSWORD, hash)).isTrue();
        assertThat(output).doesNotContain(PASSWORD);
    }

    @Test
    void cleansUpEmailAndPhoneLikeSignUp() {
        initializer("  Admin@Example.COM ", PASSWORD, " +94770000000 ").createFirstAdmin();

        var admin = saved();
        assertThat(admin.getEmail()).isEqualTo("admin@example.com");
        assertThat(admin.getPhone()).isEqualTo("+94770000000");
    }

    @Test
    void existingAdminIsNeverTouched(CapturedOutput output) {
        when(users.existsByRole(Role.ADMIN)).thenReturn(true);

        complete().createFirstAdmin();

        verify(users, never()).saveAndFlush(any());
        assertThat(output).contains("Admin exists, skipping");
    }

    @Test
    void nothingSetMeansNoAdminAndAWarning(CapturedOutput output) {
        initializer("", "", "").createFirstAdmin();

        verifyNoInteractions(users);
        assertThat(output).contains("no admin account created");
    }

    @Test
    void halfFilledSettingsStopStartUpAndNameWhatIsMissing() {
        assertThatThrownBy(() -> initializer("admin@example.com", "", "").createFirstAdmin())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Missing: ADMIN_PASSWORD, ADMIN_PHONE");
        verifyNoInteractions(users);
    }

    @Test
    void weakPasswordStopsStartUpWithoutShowingThePassword() {
        assertThatThrownBy(() -> initializer("admin@example.com", "Xq7", "0770000000").createFirstAdmin())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_PASSWORD must be 8 to 72 characters")
                .message().doesNotContain("Xq7");
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void passwordWithoutADigitBreaksTheSameRuleAsSignUp() {
        assertThatThrownBy(() -> initializer("admin@example.com", "onlyletters", "0770000000").createFirstAdmin())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_PASSWORD must contain at least one letter and one digit");
    }

    @Test
    void badPhoneAndEmailAreNamedByTheirVariables() {
        assertThatThrownBy(() -> initializer("not-an-email", PASSWORD, "0112345678").createFirstAdmin())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_EMAIL must be a valid email address")
                .hasMessageContaining("ADMIN_PHONE must be a Sri Lankan mobile number");
    }

    @Test
    void emailUsedByAnotherAccountStopsStartUp() {
        when(users.existsByEmail("admin@example.com")).thenReturn(true);

        assertThatThrownBy(() -> complete().createFirstAdmin())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_EMAIL is already used by another account");
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void phoneUsedByAnotherAccountStopsStartUp() {
        when(users.existsByPhone("+94770000000")).thenReturn(true);

        assertThatThrownBy(() -> complete().createFirstAdmin())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_PHONE is already used by another account");
    }

    @Test
    void anotherCopyCreatingTheAdminAtTheSameMomentIsFine(CapturedOutput output) {
        // First check: no admin yet. Our INSERT then loses the race, and the second check finds theirs.
        when(users.existsByRole(Role.ADMIN)).thenReturn(false, true);
        when(users.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate key"));

        assertThatNoException().isThrownBy(() -> complete().createFirstAdmin());
        assertThat(output).contains("Admin exists, skipping");
    }

    @Test
    void settingsNeverPrintThePassword() {
        assertThat(new AdminProperties("admin@example.com", PASSWORD, "0770000000").toString())
                .doesNotContain(PASSWORD)
                .contains("****");
    }
}
