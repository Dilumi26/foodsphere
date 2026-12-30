package com.foodsphere.user.auth;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.Role;
import com.foodsphere.user.account.UserSummary;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

/**
 * {@code POST /api/v1/auth/register} over HTTP: JSON in, status and JSON out, including the error
 * format. Only the web layer starts; the service is a Mockito mock.
 */
@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)   // security has its own tests (SecurityTest)
@Import(AuthControllerTest.FixedClock.class)
class AuthControllerTest {

    private static final String PATH = "/api/v1/auth/register";
    private static final Instant NOW = Instant.parse("2026-12-23T10:00:00Z");

    /** The error handler stamps a time on each error; a fixed clock makes it checkable. */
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
    private RegistrationService registrationService;

    @MockitoBean   // AuthController needs it; login is tested in LoginControllerTest
    private LoginService loginService;

    private ResultActions register(String json) throws Exception {
        return mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String body(String fullName, String email, String phone, String password) {
        return """
                {"fullName": %s, "email": %s, "phone": %s, "password": %s}"""
                .formatted(quote(fullName), quote(email), quote(phone), quote(password));
    }

    private static String quote(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }

    private static String validBody() {
        return body("Nimal Perera", "nimal@example.com", "0771234567", "kandy2026");
    }

    @Test
    void validRequestReturns201WithTheUserSummary() throws Exception {
        var id = UUID.fromString("3f6c0b9e-2d1a-4c55-9a51-6b1c2f7e8a10");
        when(registrationService.registerCustomer(any())).thenReturn(new UserSummary(id,
                "Nimal Perera", "nimal@example.com", "+94771234567", Role.CUSTOMER,
                AccountStatus.ACTIVE, NOW, null));

        register(validBody())
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.fullName").value("Nimal Perera"))
                .andExpect(jsonPath("$.email").value("nimal@example.com"))
                .andExpect(jsonPath("$.phone").value("+94771234567"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.createdAt").value("2026-12-23T10:00:00Z"))
                // Exactly the 7 agreed fields: no passwordHash, no password, no version
                .andExpect(jsonPath("$.length()").value(7))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void spacesAroundNameEmailAndPhoneAreRemovedBeforeTheRulesAreChecked() throws Exception {
        register(body("  Nimal Perera ", " nimal@example.com  ", " 0771234567 ", "kandy2026"))
                .andExpect(status().isCreated());

        verify(registrationService).registerCustomer(
                new RegisterRequest("Nimal Perera", "nimal@example.com", "0771234567", "kandy2026"));
    }

    @ParameterizedTest(name = "{0} = \"{1}\" -> {2}")
    @CsvSource(delimiter = '|', textBlock = """
            fullName | N                       | must be 2 to 100 characters
            fullName | '   '                   | is required
            email    | nimal                   | must be a valid email address
            email    | nimal@@example.com      | must be a valid email address
            phone    | 0112345678              | must be a Sri Lankan mobile number
            phone    | 94771234567             | must be a Sri Lankan mobile number
            phone    | 077123456               | must be a Sri Lankan mobile number
            password | kandy26                 | must be 8 to 72 characters
            password | kandykandy              | must contain at least one letter and one digit
            password | 2026202620              | must contain at least one letter and one digit
            """)
    void eachBrokenRuleIsReportedOnItsField(String field, String value, String message) throws Exception {
        String json = switch (field) {
            case "fullName" -> body(value, "nimal@example.com", "0771234567", "kandy2026");
            case "email" -> body("Nimal Perera", value, "0771234567", "kandy2026");
            case "phone" -> body("Nimal Perera", "nimal@example.com", value, "kandy2026");
            default -> body("Nimal Perera", "nimal@example.com", "0771234567", value);
        };

        register(json)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[?(@.field == '%s')].message".formatted(field))
                        .value(hasItem(message)));
        verify(registrationService, never()).registerCustomer(any());
    }

    @Test
    void passwordOver72CharactersIsRefused() throws Exception {
        // 74 English characters are also 74 bytes, so both length rules report it
        register(body("Nimal Perera", "nimal@example.com", "0771234567", "a1".repeat(37)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[*].field")
                        .value(org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is("password"))))
                .andExpect(jsonPath("$.details[*].message")
                        .value(hasItem("must be 8 to 72 characters")));
    }

    @Test
    void passwordOver72BytesIsRefusedEvenWhenItHas72CharactersOrFewer() throws Exception {
        // 30 Sinhala letters (3 bytes each = 90 bytes) + a digit: 31 characters, but BCrypt cannot take it
        String sinhala = "ක".repeat(30) + "1";

        register(body("Nimal Perera", "nimal@example.com", "0771234567", sinhala))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details", hasSize(1)))
                .andExpect(jsonPath("$.details[0].field").value("password"))
                .andExpect(jsonPath("$.details[0].message")
                        .value("is too long: use fewer non-English characters"));
    }

    @Test
    void emailOver254CharactersIsRefused() throws Exception {
        String longEmail = "a".repeat(64) + "@" + ("b".repeat(60) + ".").repeat(4) + "lk";

        register(body("Nimal Perera", longEmail, "0771234567", "kandy2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[?(@.field == 'email')].message")
                        .value(hasItem("must be at most 254 characters")));
    }

    @Test
    void missingFieldsAreAllListedInTheAgreedErrorFormat() throws Exception {
        register("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").value("Some fields are not valid."))
                .andExpect(jsonPath("$.path").value(PATH))
                .andExpect(jsonPath("$.timestamp").value("2026-12-23T10:00:00Z"))
                .andExpect(jsonPath("$.details", hasSize(4)))
                .andExpect(jsonPath("$.details[*].field")
                        .value(org.hamcrest.Matchers.contains("email", "fullName", "password", "phone")))
                .andExpect(jsonPath("$.details[*].message")
                        .value(org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is("is required"))));
    }

    @Test
    void bodyThatIsNotJsonIsAValidationErrorWithoutParserDetails() throws Exception {
        register("{\"fullName\": ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").value("The request body is missing or is not valid JSON."))
                .andExpect(jsonPath("$.details", hasSize(0)));
    }

    @Test
    void duplicateEmailReturns409EmailTaken() throws Exception {
        when(registrationService.registerCustomer(any())).thenThrow(new EmailTakenException());

        register(validBody())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("EMAIL_TAKEN"))
                .andExpect(jsonPath("$.message").value("An account with this email already exists."))
                .andExpect(jsonPath("$.path").value(PATH))
                .andExpect(jsonPath("$.timestamp").value("2026-12-23T10:00:00Z"))
                .andExpect(jsonPath("$.details", hasSize(0)))
                .andExpect(jsonPath("$.length()").value(6));
    }

    @Test
    void duplicatePhoneReturns409PhoneTaken() throws Exception {
        when(registrationService.registerCustomer(any())).thenThrow(new PhoneTakenException());

        register(validBody())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("PHONE_TAKEN"))
                .andExpect(jsonPath("$.message").value("An account with this phone number already exists."));
    }
}
