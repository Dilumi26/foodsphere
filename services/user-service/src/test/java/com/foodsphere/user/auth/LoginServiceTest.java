package com.foodsphere.user.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.Role;
import com.foodsphere.user.account.User;
import com.foodsphere.user.account.UserRepository;
import com.foodsphere.user.jwt.AccessToken;
import com.foodsphere.user.jwt.JwtService;
import com.foodsphere.user.token.IssuedRefreshToken;
import com.foodsphere.user.token.RefreshTokenService;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

/** Every sign-in case, with fakes (Mockito) for the database and the token services. */
@ExtendWith(MockitoExtension.class)
class LoginServiceTest {

    private static final String EMAIL = "nimal@example.com";
    private static final String PASSWORD = "kandy2026";
    private static final UUID USER_ID = UUID.fromString("3f6c0b9e-2d1a-4c55-9a51-6b1c2f7e8a10");
    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");

    @Mock
    private UserRepository users;
    @Mock
    private JwtService jwtService;
    @Mock
    private RefreshTokenService refreshTokens;

    // A real BCrypt encoder (lowest cost, for speed), wrapped in a spy so tests can count its checks
    private final BCryptPasswordEncoder passwordEncoder = spy(new BCryptPasswordEncoder(4));

    private LoginService service;

    @BeforeEach
    void setUp() {
        service = new LoginService(users, passwordEncoder, jwtService, refreshTokens);
    }

    /** A stored account with PASSWORD as its password. */
    private User account(AccountStatus status) {
        var user = new User(EMAIL, "+94771234567", passwordEncoder.encode(PASSWORD), "Nimal Perera",
                Role.CUSTOMER, status);
        ReflectionTestUtils.setField(user, "id", USER_ID); // the database would set it
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        return user;
    }

    private void tokensAreIssued() {
        when(jwtService.createAccessToken(any(), any(), any()))
                .thenReturn(new AccessToken("access.token.value", NOW, NOW.plusSeconds(900)));
        when(refreshTokens.issue(USER_ID))
                .thenReturn(new IssuedRefreshToken("r".repeat(64), NOW.plusSeconds(7 * 24 * 3600)));
    }

    private static LoginRequest request(String email, String password) {
        return new LoginRequest(email, password);
    }

    /** How many times BCrypt compared a password (the dummy-hash setup is not a comparison). */
    private void bcryptCheckedOnce() {
        verify(passwordEncoder, times(1)).matches(any(), anyString());
    }

    private void noTokensIssued() {
        verify(jwtService, never()).createAccessToken(any(), any(), any());
        verify(refreshTokens, never()).issue(any());
    }

    @Test
    void rightPasswordGivesBothTokensAndTheUser() {
        account(AccountStatus.ACTIVE);
        tokensAreIssued();

        var response = service.login(request(EMAIL, PASSWORD));

        assertThat(response.accessToken()).isEqualTo("access.token.value");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(900);
        assertThat(response.refreshToken()).isEqualTo("r".repeat(64));
        assertThat(response.user()).isEqualTo(new TokenResponse.SignedInUser(
                USER_ID, "Nimal Perera", Role.CUSTOMER, AccountStatus.ACTIVE));
        verify(jwtService).createAccessToken(USER_ID, Role.CUSTOMER, AccountStatus.ACTIVE);
        verify(refreshTokens).issue(USER_ID);
    }

    @Test
    void emailIsMatchedWithoutCaseOrSpaces() {
        account(AccountStatus.ACTIVE);
        tokensAreIssued();

        service.login(request("  Nimal@Example.COM ", PASSWORD));

        verify(users).findByEmail(EMAIL);
    }

    @ParameterizedTest
    @EnumSource(value = AccountStatus.class, names = {"PENDING_APPROVAL", "REJECTED"})
    void pendingAndRejectedAccountsSignInWithTheirStatusInTheToken(AccountStatus status) {
        account(status);
        tokensAreIssued();

        var response = service.login(request(EMAIL, PASSWORD));

        verify(jwtService).createAccessToken(USER_ID, Role.CUSTOMER, status);
        assertThat(response.user().status()).isEqualTo(status);
    }

    @Test
    void wrongPasswordIsInvalidCredentials() {
        account(AccountStatus.ACTIVE);

        assertThatThrownBy(() -> service.login(request(EMAIL, "wrong-password1")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Email or password is incorrect.");
        noTokensIssued();
    }

    @Test
    void unknownEmailGivesExactlyTheSameAnswerAsAWrongPassword() {
        when(users.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(request("nobody@example.com", PASSWORD)))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Email or password is incorrect.");
        noTokensIssued();
    }

    @Test
    void unknownEmailStillRunsBcryptSoItTakesTheSameTime() {
        when(users.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(request("nobody@example.com", PASSWORD)))
                .isInstanceOf(InvalidCredentialsException.class);
        bcryptCheckedOnce();
    }

    @Test
    void wrongPasswordRunsBcryptOnceToo() {
        account(AccountStatus.ACTIVE);

        assertThatThrownBy(() -> service.login(request(EMAIL, "wrong-password1")))
                .isInstanceOf(InvalidCredentialsException.class);
        bcryptCheckedOnce();
    }

    @Test
    void deletedAccountIsInvalidCredentialsEvenWithTheRightPassword() {
        account(AccountStatus.DELETED);

        assertThatThrownBy(() -> service.login(request(EMAIL, PASSWORD)))
                .isInstanceOf(InvalidCredentialsException.class);
        bcryptCheckedOnce();
        noTokensIssued();
    }

    @Test
    void suspendedAccountWithTheRightPasswordIsTold() {
        account(AccountStatus.SUSPENDED);

        assertThatThrownBy(() -> service.login(request(EMAIL, PASSWORD)))
                .isInstanceOf(AccountSuspendedException.class)
                .hasMessage("This account is suspended. Contact support.");
        noTokensIssued();
    }

    @Test
    void suspendedAccountWithAWrongPasswordLearnsNothing() {
        account(AccountStatus.SUSPENDED);

        // A stranger guessing must not find out that the account exists and is suspended
        assertThatThrownBy(() -> service.login(request(EMAIL, "wrong-password1")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void passwordOver72BytesIsWrongNotACrash() {
        account(AccountStatus.ACTIVE);
        // 30 Sinhala letters = 90 bytes: BCrypt itself would throw on this
        String tooLong = "ක".repeat(30) + "1";

        assertThatThrownBy(() -> service.login(request(EMAIL, tooLong)))
                .isInstanceOf(InvalidCredentialsException.class);
        bcryptCheckedOnce();
    }

    @Test
    void responseToStringHidesBothTokens() {
        account(AccountStatus.ACTIVE);
        tokensAreIssued();

        String printed = service.login(request(EMAIL, PASSWORD)).toString();

        assertThat(printed).doesNotContain("access.token.value").doesNotContain("r".repeat(64));
    }
}
