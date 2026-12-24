package com.foodsphere.user.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodsphere.user.TestcontainersConfig;
import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.Role;
import com.foodsphere.user.account.User;
import com.foodsphere.user.account.UserRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registration end to end: HTTP request, validation, service, BCrypt and a real PostgreSQL
 * (Testcontainers), so the duplicate check runs against the real unique constraints.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfig.class)
@Transactional   // MockMvc runs in the test's thread, so the requests' rows are rolled back too
class RegistrationIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private ResultActions register(String email, String phone) throws Exception {
        String json = """
                {"fullName": "Nimal Perera", "email": "%s", "phone": "%s", "password": "kandy2026"}"""
                .formatted(email, phone);
        return mvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void registersACustomerAndStoresOnlyTheHash() throws Exception {
        register("Nimal@Example.com", "0771234567")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.createdAt").isNotEmpty());

        var stored = users.findByEmail("nimal@example.com").orElseThrow();
        assertThat(stored.getPhone()).isEqualTo("+94771234567");
        assertThat(stored.getPasswordHash()).startsWith("$2a$10$");
        assertThat(passwordEncoder.matches("kandy2026", stored.getPasswordHash())).isTrue();
    }

    @Test
    void sameEmailTwiceIsRefusedWith409() throws Exception {
        register("nimal@example.com", "0771234567").andExpect(status().isCreated());

        // Different letter case and phone: still the same email
        register("NIMAL@example.com", "0779999999")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("EMAIL_TAKEN"));

        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void samePhoneTwiceIsRefusedWith409() throws Exception {
        register("nimal@example.com", "0771234567").andExpect(status().isCreated());

        // The same number typed with the country code
        register("kamala@example.com", "+94771234567")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("PHONE_TAKEN"));
    }

    @ParameterizedTest
    @CsvSource({
            "nimal@example.com,  +94779999999, " + RegistrationService.EMAIL_UNIQUE_CONSTRAINT,
            "kamala@example.com, +94771234567, " + RegistrationService.PHONE_UNIQUE_CONSTRAINT
    })
    void databaseReportsTheConstraintNamesTheServiceExpects(String email, String phone,
                                                            String constraint) {
        // Skip the service's checks and insert directly, as the second of two simultaneous
        // sign-ups would. If a migration ever renamed the constraints, the service's 409 for
        // that case would silently become a 500: this test would catch it.
        users.saveAndFlush(new User("nimal@example.com", "+94771234567", "hash", "Nimal Perera",
                Role.CUSTOMER, AccountStatus.ACTIVE));

        var thrown = catchThrowableOfType(DataIntegrityViolationException.class,
                () -> users.saveAndFlush(new User(email, phone, "hash", "Kamala Silva",
                        Role.CUSTOMER, AccountStatus.ACTIVE)));

        assertThat(thrown).isNotNull();
        assertThat(thrown.getCause()).isInstanceOf(ConstraintViolationException.class);
        assertThat(((ConstraintViolationException) thrown.getCause()).getConstraintName())
                .isEqualTo(constraint);
    }
}
