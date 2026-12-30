package com.foodsphere.user.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.ApplicationStatus;
import com.foodsphere.user.account.ApplicationType;
import com.foodsphere.user.account.Role;
import com.foodsphere.user.account.UserSummary;
import com.foodsphere.user.common.ClockConfig;
import com.foodsphere.user.common.ConflictException;
import com.foodsphere.user.common.NotFoundException;
import com.foodsphere.user.common.SecurityConfig;
import com.foodsphere.user.jwt.JwtProperties;
import com.foodsphere.user.jwt.JwtService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The admin endpoints over HTTP, with the real security rules and real tokens; the services are mocks. */
@WebMvcTest(ApplicationController.class)
@Import({SecurityConfig.class, ClockConfig.class, ApplicationControllerTest.Tokens.class})
class ApplicationControllerTest {

    private static final String PATH = "/api/v1/users/applications";
    private static final UUID ID = UUID.randomUUID();
    private static final UUID CALLER = UUID.randomUUID();
    private static final String GOOD_REASON = "{\"reason\": \"No such address\"}";

    @TestConfiguration
    static class Tokens {
        @Bean
        JwtService jwtService(Clock clock) {
            return new JwtService(new JwtProperties("test-only-jwt-secret-0123456789abcdefghijklmnop",
                    "foodsphere-user-service", Duration.ofMinutes(15), Duration.ofSeconds(30)), clock);
        }
    }

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JwtService jwtService;
    @MockitoBean
    private ApplicationQueryService queries;
    @MockitoBean
    private ApplicationReviewService reviews;

    private ResultActions sendAs(Role role, MockHttpServletRequestBuilder request) throws Exception {
        String token = jwtService.createAccessToken(CALLER, role, AccountStatus.ACTIVE).value();
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private static MockHttpServletRequestBuilder reject(String body) {
        return post(PATH + "/" + ID + "/reject").contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static ApplicationSummary summary(ApplicationStatus status, String reason) {
        var applicant = new UserSummary(UUID.randomUUID(), "Kamala Silva", "kamala@example.com", "+94771234567",
                Role.RESTAURANT_OWNER, AccountStatus.PENDING_APPROVAL, Instant.EPOCH, null);
        return new ApplicationSummary(ID, ApplicationType.RESTAURANT_OWNER, status, "Kandy Kitchen", reason,
                Instant.EPOCH, null, null, applicant);
    }

    @Test
    void listsWithFiltersAndPaging() throws Exception {
        var page = PageRequest.of(1, 5, Sort.by("submittedAt"));
        when(queries.list(ApplicationStatus.PENDING, ApplicationType.RESTAURANT_OWNER, page))
                .thenReturn(new PageImpl<>(List.of(summary(ApplicationStatus.PENDING, null)), page, 6));

        sendAs(Role.ADMIN, get(PATH + "?status=PENDING&type=RESTAURANT_OWNER&page=1&size=5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(ID.toString()))
                .andExpect(jsonPath("$.content[0].restaurantName").value("Kandy Kitchen"))
                .andExpect(jsonPath("$.content[0].applicant.email").value("kamala@example.com"))
                .andExpect(jsonPath("$.page.number").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(6))
                .andExpect(jsonPath("$.page.totalPages").value(2));
    }

    @Test
    void withoutParametersListsEverythingOldestFirst() throws Exception {
        when(queries.list(any(), any(), any())).thenReturn(new PageImpl<>(List.of()));

        sendAs(Role.ADMIN, get(PATH)).andExpect(status().isOk());

        verify(queries).list(isNull(), isNull(), eq(PageRequest.of(0, 20, Sort.by("submittedAt"))));
    }

    @Test
    void neverMoreThan100PerPage() throws Exception {
        when(queries.list(any(), any(), any())).thenReturn(new PageImpl<>(List.of()));

        sendAs(Role.ADMIN, get(PATH + "?size=5000")).andExpect(status().isOk());

        verify(queries).list(isNull(), isNull(), eq(PageRequest.of(0, 100, Sort.by("submittedAt"))));
    }

    @Test
    void unknownFilterValueIs400() throws Exception {
        sendAs(Role.ADMIN, get(PATH + "?status=WAITING"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[0].field").value("status"));
    }

    @Test
    void approvesAsTheAdminInTheToken() throws Exception {
        when(queries.get(ID)).thenReturn(summary(ApplicationStatus.APPROVED, null));

        sendAs(Role.ADMIN, post(PATH + "/" + ID + "/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        verify(reviews).approve(ID, CALLER);
    }

    @Test
    void rejectsWithTheReason() throws Exception {
        when(queries.get(ID)).thenReturn(summary(ApplicationStatus.REJECTED, "No such address"));

        sendAs(Role.ADMIN, reject(GOOD_REASON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reason").value("No such address"));

        verify(reviews).reject(ID, CALLER, new RejectRequest("No such address"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"reason\": \"    \"}", "{\"reason\": \" no  \"}"})
    void rejectingNeedsARealReason(String body) throws Exception {
        sendAs(Role.ADMIN, reject(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[0].field").value("reason"));
        verifyNoInteractions(reviews);
    }

    @Test
    void alreadyReviewedIs409AndUnknownIs404() throws Exception {
        doThrow(new ConflictException("This application was already reviewed.")).when(reviews).approve(ID, CALLER);
        sendAs(Role.ADMIN, post(PATH + "/" + ID + "/approve"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("CONFLICT"));

        doThrow(new NotFoundException("Application not found.")).when(reviews).reject(eq(ID), eq(CALLER), any());
        sendAs(Role.ADMIN, reject(GOOD_REASON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, mode = EnumSource.Mode.EXCLUDE, names = "ADMIN")
    void nonAdminsGet403Everywhere(Role role) throws Exception {
        for (var request : List.of(get(PATH), post(PATH + "/" + ID + "/approve"), reject(GOOD_REASON))) {
            sendAs(role, request)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
        }
        verifyNoInteractions(queries, reviews);
    }

    @Test
    void withoutATokenIs401() throws Exception {
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        verifyNoInteractions(queries);
    }
}
