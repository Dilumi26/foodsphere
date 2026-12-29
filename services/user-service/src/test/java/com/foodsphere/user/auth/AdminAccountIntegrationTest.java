package com.foodsphere.user.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodsphere.user.TestcontainersConfig;
import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.Role;
import com.foodsphere.user.account.UserRepository;
import com.foodsphere.user.jwt.JwtService;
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

/**
 * The whole service started with the three admin settings, as Docker Compose would start it.
 * Its own Spring context (different settings), so it gets its own empty database.
 */
@SpringBootTest(properties = {
        "foodsphere.admin.email=Admin@Example.com",
        "foodsphere.admin.password=Kandy-Admin-2026",
        "foodsphere.admin.phone=0770000000"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfig.class)
class AdminAccountIntegrationTest {

    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private MockMvc mvc;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private AdminAccountInitializer initializer;

    private long adminCount() {
        return users.findAll().stream().filter(u -> u.getRole() == Role.ADMIN).count();
    }

    @Test
    void adminExistsAsSoonAsTheServiceHasStarted() {
        var admin = users.findByEmail("admin@example.com").orElseThrow();

        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(admin.getPhone()).isEqualTo("+94770000000");
        assertThat(passwordEncoder.matches("Kandy-Admin-2026", admin.getPasswordHash())).isTrue();
    }

    @Test
    void adminSignsInAndGetsAnAdminToken() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "admin@example.com", "password": "Kandy-Admin-2026"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andReturn().getResponse().getContentAsString();

        var verified = jwtService.verify(JsonPath.read(body, "$.accessToken"));
        assertThat(verified.role()).isEqualTo(Role.ADMIN);
    }

    @Test
    void startingAgainNeverCreatesASecondAdminOrChangesThePassword() {
        String hashBefore = users.findByEmail("admin@example.com").orElseThrow().getPasswordHash();

        initializer.createFirstAdmin();   // what the next restart does

        assertThat(adminCount()).isEqualTo(1);
        assertThat(users.findByEmail("admin@example.com").orElseThrow().getPasswordHash())
                .isEqualTo(hashBefore);
    }
}
