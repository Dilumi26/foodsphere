package com.foodsphere.user.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodsphere.user.TestcontainersConfig;
import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.Role;
import com.foodsphere.user.jwt.JwtService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The security rules in the whole service, as Docker runs it (issue #38): the real configuration,
 * the real JwtService and the real error handler together.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfig.class)
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtService jwtService;

    private String bearer(AccountStatus status) {
        return "Bearer " + jwtService.createAccessToken(UUID.randomUUID(), Role.CUSTOMER, status).value();
    }

    @Test
    void healthCheckNeedsNoToken() throws Exception {
        // Docker's health check and the gateway call it without a token
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void protectedAddressWithoutTokenIs401() throws Exception {
        mvc.perform(get("/api/v1/orders"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHENTICATED"));
    }

    @Test
    void aValidTokenGetsPastSecurity() throws Exception {
        // No endpoint lives here yet, so getting past security means reaching the 404
        mvc.perform(get("/api/v1/orders").header(HttpHeaders.AUTHORIZATION, bearer(AccountStatus.ACTIVE)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void pendingAccountIsStoppedBeforeTheEndpoint() throws Exception {
        mvc.perform(get("/api/v1/orders").header(HttpHeaders.AUTHORIZATION, bearer(AccountStatus.PENDING_APPROVAL)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCOUNT_PENDING"));
    }
}
