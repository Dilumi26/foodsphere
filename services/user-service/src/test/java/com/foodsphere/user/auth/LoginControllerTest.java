package com.foodsphere.user.auth;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** {@code POST /api/v1/auth/login} over HTTP; the login service is a Mockito mock. */
@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)   // security has its own tests (SecurityTest)
@Import(LoginControllerTest.FixedClock.class)
class LoginControllerTest {

    private static final String PATH = "/api/v1/auth/login";
    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");

    @TestConfiguration
    static class FixedClock {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private LoginService loginService;

    @MockitoBean   // AuthController needs it; registration is tested in AuthControllerTest
    private RegistrationService registrationService;

    private ResultActions login(String json) throws Exception {
        return mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static final String VALID = """
            {"email": "nimal@example.com", "password": "kandy2026"}""";

    @Test
    void rightCredentialsReturn200WithTheAgreedTokenResponse() throws Exception {
        var id = UUID.fromString("3f6c0b9e-2d1a-4c55-9a51-6b1c2f7e8a10");
        when(loginService.login(any())).thenReturn(new TokenResponse("eyJ.access.token", "Bearer", 900,
                "r".repeat(64),
                new TokenResponse.SignedInUser(id, "Nimal Perera", Role.CUSTOMER, AccountStatus.ACTIVE)));

        login(VALID)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("eyJ.access.token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.refreshToken").value("r".repeat(64)))
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$.user.id").value(id.toString()))
                .andExpect(jsonPath("$.user.fullName").value("Nimal Perera"))
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.user.status").value("ACTIVE"))
                // Only the 4 agreed fields: no email, phone or hash in the sign-in answer
                .andExpect(jsonPath("$.user.length()").value(4));
    }

    @Test
    void tokensAreMarkedNotToBeCached() throws Exception {
        when(loginService.login(any())).thenReturn(new TokenResponse("a", "Bearer", 900, "r", null));

        login(VALID).andExpect(header().string("Cache-Control", "no-store"));
    }

    @Test
    void emailIsTrimmedBeforeTheServiceSeesIt() throws Exception {
        when(loginService.login(any())).thenReturn(new TokenResponse("a", "Bearer", 900, "r", null));

        login("""
                {"email": "  nimal@example.com ", "password": "kandy2026"}""");

        verify(loginService).login(new LoginRequest("nimal@example.com", "kandy2026"));
    }

    @Test
    void wrongCredentialsReturn401InTheErrorFormat() throws Exception {
        when(loginService.login(any())).thenThrow(new InvalidCredentialsException());

        login(VALID)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Email or password is incorrect."))
                .andExpect(jsonPath("$.path").value(PATH))
                .andExpect(jsonPath("$.timestamp").value("2026-12-24T10:00:00Z"))
                .andExpect(jsonPath("$.details", hasSize(0)));
    }

    @Test
    void suspendedAccountReturns403() throws Exception {
        when(loginService.login(any())).thenThrow(new AccountSuspendedException());

        login(VALID)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCOUNT_SUSPENDED"));
    }

    @Test
    void missingFieldsReturn400AndNeverReachTheService() throws Exception {
        login("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[*].field").value(contains("email", "password")));
        verify(loginService, never()).login(any());
    }

    @Test
    void emptyPasswordIsAValidationErrorNotAWrongPassword() throws Exception {
        login("""
                {"email": "nimal@example.com", "password": ""}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0].field").value("password"))
                .andExpect(jsonPath("$.details[0].message").value("is required"));
    }

    @Test
    void shortPasswordIsNotJudgedByTheRegistrationRules() throws Exception {
        // "abc" breaks the sign-up rules, but sign-in must not reveal them: it is just checked
        when(loginService.login(any())).thenThrow(new InvalidCredentialsException());

        login("""
                {"email": "nimal@example.com", "password": "abc"}""")
                .andExpect(status().isUnauthorized());
    }
}
