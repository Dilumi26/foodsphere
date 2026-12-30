package com.foodsphere.user.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.Role;
import com.foodsphere.user.jwt.JwtProperties;
import com.foodsphere.user.jwt.JwtService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The security rules of user-service (issue #38, agreement §2, §5, §6): who may call what, and the
 * error each refusal gives.
 *
 * <p>A small controller that exists only in this test stands in for the real endpoints. The tokens
 * are real: made by {@link JwtService} with the test secret, and checked by the real filter.
 */
@WebMvcTest(SecurityTest.ProbeController.class)
@Import({SecurityConfig.class, SecurityTest.ProbeController.class, SecurityTest.TestBeans.class})
class SecurityTest {

    private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");
    private static final String SECRET = "test-only-jwt-secret-0123456789abcdefghijklmnop";
    private static final UUID USER_ID = UUID.fromString("3f6c0b9e-2d1a-4c55-9a51-6b1c2f7e8a10");

    private static JwtProperties properties(String secret) {
        return new JwtProperties(secret, "foodsphere-user-service", Duration.ofMinutes(15), Duration.ofSeconds(30));
    }

    /** A fixed clock, and the JwtService that both makes the test tokens and checks them. */
    @TestConfiguration
    static class TestBeans {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }

        @Bean
        JwtService jwtService(Clock clock) {
            return new JwtService(properties(SECRET), clock);
        }
    }

    /** Stands in for real endpoints, one per kind of rule. Test-only: never part of the service. */
    @TestComponent   // keeps it out of the full-application tests, where it would clash with the real endpoints
    @RestController
    static class ProbeController {

        @GetMapping("/api/v1/users/me")
        public String me(@AuthenticationPrincipal CurrentUser me) {
            return me.id().toString();
        }

        @GetMapping("/api/v1/users/me/addresses")
        public String activeOnly(@AuthenticationPrincipal CurrentUser me) {
            return "addresses of " + me.id();
        }

        @PreAuthorize("hasRole('ADMIN')")
        @GetMapping("/api/v1/users/applications")
        public String adminOnly() {
            return "applications";
        }

        @PostMapping("/api/v1/auth/refresh")
        public String publicEndpoint() {
            return "refreshed";
        }

        @PostMapping("/api/v1/auth/logout")
        public String signOut(@AuthenticationPrincipal CurrentUser me) {
            return "signed out " + me.id();
        }
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtService jwtService;

    private String token(Role role, AccountStatus status) {
        return jwtService.createAccessToken(USER_ID, role, status).value();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    /** The agreed error shape, with the expected status and code. */
    private static void assertError(ResultActions result, int status, String code, String path) throws Exception {
        result.andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.error").value(code))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.path").value(path))
                .andExpect(jsonPath("$.timestamp").value("2026-12-30T10:00:00Z"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.length()").value(6));
    }

    @Nested
    class WithoutAValidToken {

        @Test
        void noTokenIs401() throws Exception {
            var result = mvc.perform(get("/api/v1/users/me/addresses"));
            assertError(result, 401, "UNAUTHENTICATED", "/api/v1/users/me/addresses");
            result.andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"not-a-jwt", "a.b.c", ""})
        void malformedTokenIs401(String token) throws Exception {
            assertError(mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(token))),
                    401, "UNAUTHENTICATED", "/api/v1/users/me");
        }

        @Test
        void expiredTokenIs401() throws Exception {
            // Made 20 minutes ago: 15 minutes of life plus 30 s of clock skew have passed
            var past = new JwtService(properties(SECRET), Clock.fixed(NOW.minus(Duration.ofMinutes(20)), ZoneOffset.UTC));
            String expired = past.createAccessToken(USER_ID, Role.CUSTOMER, AccountStatus.ACTIVE).value();

            assertError(mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(expired))),
                    401, "UNAUTHENTICATED", "/api/v1/users/me");
        }

        @Test
        void tokenSignedWithAnotherSecretIs401() throws Exception {
            var stranger = new JwtService(properties("someone-elses-secret-0123456789abcdef"), Clock.fixed(NOW, ZoneOffset.UTC));
            String forged = stranger.createAccessToken(USER_ID, Role.ADMIN, AccountStatus.ACTIVE).value();

            assertError(mvc.perform(get("/api/v1/users/applications").header(HttpHeaders.AUTHORIZATION, bearer(forged))),
                    401, "UNAUTHENTICATED", "/api/v1/users/applications");
        }

        @Test
        void tokenWithoutTheBearerWordIsIgnored() throws Exception {
            String valid = token(Role.CUSTOMER, AccountStatus.ACTIVE);
            assertError(mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, valid)),
                    401, "UNAUTHENTICATED", "/api/v1/users/me");
        }

        @Test
        void signOutNeedsAToken() throws Exception {
            assertError(mvc.perform(post("/api/v1/auth/logout")), 401, "UNAUTHENTICATED", "/api/v1/auth/logout");
        }
    }

    @Nested
    class PublicAddresses {

        @Test
        void needNoToken() throws Exception {
            mvc.perform(post("/api/v1/auth/refresh"))
                    .andExpect(status().isOk())
                    .andExpect(content().string("refreshed"));
        }

        @Test
        void stillWorkWithAnExpiredToken() throws Exception {
            // An app whose access token has just expired must still be able to refresh it
            var past = new JwtService(properties(SECRET), Clock.fixed(NOW.minus(Duration.ofHours(1)), ZoneOffset.UTC));
            String expired = past.createAccessToken(USER_ID, Role.CUSTOMER, AccountStatus.ACTIVE).value();

            mvc.perform(post("/api/v1/auth/refresh").header(HttpHeaders.AUTHORIZATION, bearer(expired)))
                    .andExpect(status().isOk());
        }

        @Test
        void needNoCsrfToken() throws Exception {
            // A POST without a CSRF token: fine, because sign-in uses no cookies (see SecurityConfig)
            mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    class ActiveAccounts {

        @Test
        void areKnownByTheIdInTheirToken() throws Exception {
            mvc.perform(get("/api/v1/users/me/addresses")
                            .header(HttpHeaders.AUTHORIZATION, bearer(token(Role.CUSTOMER, AccountStatus.ACTIVE))))
                    .andExpect(status().isOk())
                    .andExpect(content().string("addresses of " + USER_ID));
        }

        @Test
        void bearerMayBeWrittenInAnyCase() throws Exception {
            mvc.perform(get("/api/v1/users/me")
                            .header(HttpHeaders.AUTHORIZATION, "bearer " + token(Role.CUSTOMER, AccountStatus.ACTIVE)))
                    .andExpect(status().isOk());
        }

        @Test
        void canSignOut() throws Exception {
            mvc.perform(post("/api/v1/auth/logout")
                            .header(HttpHeaders.AUTHORIZATION, bearer(token(Role.CUSTOMER, AccountStatus.ACTIVE))))
                    .andExpect(status().isOk())
                    .andExpect(content().string("signed out " + USER_ID));
        }

        @ParameterizedTest
        @EnumSource(value = Role.class, names = {"CUSTOMER", "RESTAURANT_OWNER", "DRIVER"})
        void withoutTheAdminRoleGet403AccessDenied(Role role) throws Exception {
            assertError(mvc.perform(get("/api/v1/users/applications")
                            .header(HttpHeaders.AUTHORIZATION, bearer(token(role, AccountStatus.ACTIVE)))),
                    403, "ACCESS_DENIED", "/api/v1/users/applications");
        }

        @Test
        void adminsReachAdminEndpoints() throws Exception {
            mvc.perform(get("/api/v1/users/applications")
                            .header(HttpHeaders.AUTHORIZATION, bearer(token(Role.ADMIN, AccountStatus.ACTIVE))))
                    .andExpect(status().isOk())
                    .andExpect(content().string("applications"));
        }
    }

    @Nested
    class AccountsNotActive {

        @ParameterizedTest
        @EnumSource(value = AccountStatus.class, names = {"PENDING_APPROVAL", "REJECTED"})
        void mayStillSeeTheirOwnProfile(AccountStatus status) throws Exception {
            mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(token(Role.DRIVER, status))))
                    .andExpect(status().isOk())
                    .andExpect(content().string(USER_ID.toString()));
        }

        @ParameterizedTest
        @EnumSource(value = AccountStatus.class, names = {"PENDING_APPROVAL", "REJECTED"})
        void getAccountPendingForAnythingElse(AccountStatus status) throws Exception {
            assertError(mvc.perform(get("/api/v1/users/me/addresses")
                            .header(HttpHeaders.AUTHORIZATION, bearer(token(Role.DRIVER, status)))),
                    403, "ACCOUNT_PENDING", "/api/v1/users/me/addresses");
        }

        @Test
        void mayStillSignOut() throws Exception {
            mvc.perform(post("/api/v1/auth/logout")
                            .header(HttpHeaders.AUTHORIZATION, bearer(token(Role.DRIVER, AccountStatus.PENDING_APPROVAL))))
                    .andExpect(status().isOk());
        }

        @Test
        void suspendedGetAccountSuspended() throws Exception {
            // A token made before the suspension still works for up to 15 minutes (ADR 0013), but not here
            assertError(mvc.perform(get("/api/v1/users/me/addresses")
                            .header(HttpHeaders.AUTHORIZATION, bearer(token(Role.CUSTOMER, AccountStatus.SUSPENDED)))),
                    403, "ACCOUNT_SUSPENDED", "/api/v1/users/me/addresses");
        }

        @Test
        void aSuspendedAdminCannotUseAdminEndpoints() throws Exception {
            assertError(mvc.perform(get("/api/v1/users/applications")
                            .header(HttpHeaders.AUTHORIZATION, bearer(token(Role.ADMIN, AccountStatus.SUSPENDED)))),
                    403, "ACCOUNT_SUSPENDED", "/api/v1/users/applications");
        }
    }
}
