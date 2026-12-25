package com.foodsphere.user.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodsphere.user.TestcontainersConfig;
import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.Role;
import com.foodsphere.user.account.User;
import com.foodsphere.user.account.UserRepository;
import com.foodsphere.user.jwt.JwtService;
import com.foodsphere.user.token.RefreshTokenRepository;
import com.foodsphere.user.token.RefreshTokenService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Register, then sign in, against a real PostgreSQL (Testcontainers) with the real token code. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfig.class)
@Transactional   // MockMvc runs in the test's thread, so the requests' rows are rolled back too
class LoginIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private RefreshTokenRepository refreshTokens;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JwtService jwtService;

    private ResultActions post(String path, String json) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions login(String email, String password) throws Exception {
        return post("/api/v1/auth/login", """
                {"email": "%s", "password": "%s"}""".formatted(email, password));
    }

    /** A stored account, as an admin action or another flow would leave it. */
    private User storedAccount(String email, Role role, AccountStatus status) {
        return users.saveAndFlush(new User(email, "+94770000009", passwordEncoder.encode("kandy2026"),
                "Test User", role, status));
    }

    @Test
    void registeredCustomerSignsInAndGetsWorkingTokens() throws Exception {
        post("/api/v1/auth/register", """
                {"fullName": "Nimal Perera", "email": "nimal@example.com",
                 "phone": "0771234567", "password": "kandy2026"}""")
                .andExpect(status().isCreated());

        String body = login("Nimal@Example.com", "kandy2026")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"))
                .andReturn().getResponse().getContentAsString();

        // The access token is a real JWT that JwtService accepts, for this user
        String accessToken = JsonPath.read(body, "$.accessToken");
        var verified = jwtService.verify(accessToken);
        var user = users.findByEmail("nimal@example.com").orElseThrow();
        assertThat(verified.userId()).isEqualTo(user.getId());
        assertThat(verified.role()).isEqualTo(Role.CUSTOMER);
        assertThat(verified.status()).isEqualTo(AccountStatus.ACTIVE);

        // The database holds the refresh token's hash, never the token itself
        String refreshToken = JsonPath.read(body, "$.refreshToken");
        var rows = refreshTokens.findAll();
        assertThat(rows).hasSize(1);
        assertThat(rows.getFirst().getTokenHash())
                .isEqualTo(RefreshTokenService.hash(refreshToken))
                .isNotEqualTo(refreshToken);
        assertThat(rows.getFirst().getUserId()).isEqualTo(user.getId());
        assertThat(rows.getFirst().getRevokedAt()).isNull();
    }

    @Test
    void wrongPasswordAndUnknownEmailGetTheSameAnswer() throws Exception {
        storedAccount("nimal@example.com", Role.CUSTOMER, AccountStatus.ACTIVE);

        String wrongPassword = login("nimal@example.com", "wrong-password1")
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        String unknownEmail = login("nobody@example.com", "kandy2026")
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        // Same code and message; only the time stamp may differ
        assertThat(JsonPath.<String>read(wrongPassword, "$.error"))
                .isEqualTo(JsonPath.<String>read(unknownEmail, "$.error"))
                .isEqualTo("INVALID_CREDENTIALS");
        assertThat(JsonPath.<String>read(wrongPassword, "$.message"))
                .isEqualTo(JsonPath.<String>read(unknownEmail, "$.message"));
        assertThat(refreshTokens.count()).isZero();
    }

    @Test
    void pendingDriverSignsInWithPendingStatusInTheToken() throws Exception {
        storedAccount("driver@example.com", Role.DRIVER, AccountStatus.PENDING_APPROVAL);

        String body = login("driver@example.com", "kandy2026")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.status").value("PENDING_APPROVAL"))
                .andReturn().getResponse().getContentAsString();

        var verified = jwtService.verify(JsonPath.read(body, "$.accessToken"));
        assertThat(verified.role()).isEqualTo(Role.DRIVER);
        assertThat(verified.status()).isEqualTo(AccountStatus.PENDING_APPROVAL);
    }

    @Test
    void suspendedAccountGets403AndNoTokens() throws Exception {
        storedAccount("nimal@example.com", Role.CUSTOMER, AccountStatus.SUSPENDED);

        login("nimal@example.com", "kandy2026")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCOUNT_SUSPENDED"));
        assertThat(refreshTokens.count()).isZero();
    }

    @Test
    void eachSignInGetsItsOwnRefreshTokenFamily() throws Exception {
        storedAccount("nimal@example.com", Role.CUSTOMER, AccountStatus.ACTIVE);

        login("nimal@example.com", "kandy2026").andExpect(status().isOk());
        login("nimal@example.com", "kandy2026").andExpect(status().isOk());

        // Two devices: two independent sessions, so signing out of one keeps the other
        var families = refreshTokens.findAll().stream().map(t -> t.getFamilyId()).distinct().toList();
        assertThat(families).hasSize(2);
    }
}
