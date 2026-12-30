package com.foodsphere.user.common;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.foodsphere.user.token.InvalidRefreshTokenException;
import com.foodsphere.user.token.InvalidResetTokenException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.function.Supplier;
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
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Every kind of error comes back in the agreed shape (agreement §6, issue #39).
 *
 * <p>A small controller that exists only in this test throws each error; the real
 * {@link GlobalExceptionHandler} turns it into JSON. Only the web layer starts.
 */
@WebMvcTest(GlobalExceptionHandlerTest.ThrowingController.class)
@AutoConfigureMockMvc(addFilters = false)   // security has its own tests (SecurityTest)
@Import({GlobalExceptionHandlerTest.ThrowingController.class, GlobalExceptionHandlerTest.FixedClock.class})
class GlobalExceptionHandlerTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

    /** The error handler stamps a time on each error; a fixed clock makes it checkable. */
    @TestConfiguration
    static class FixedClock {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    record NameBody(@NotBlank(message = "is required") String name) {
    }

    /** Endpoints that only fail, one way each. Test-only: never part of the real service. */
    @RestController
    @RequestMapping("/test")
    static class ThrowingController {

        @GetMapping("/api/{code}")
        String apiError(@PathVariable String code) {
            Supplier<ApiException> error = switch (code) {
                case "not-found" -> () -> new NotFoundException("Address not found.");
                case "conflict" -> () -> new ConflictException("This application was already reviewed.");
                case "forbidden" -> ForbiddenException::new;
                case "pending" -> AccountPendingException::new;
                case "unauthenticated" -> UnauthenticatedException::new;
                case "refresh" -> InvalidRefreshTokenException::new;
                case "reset" -> InvalidResetTokenException::new;
                default -> throw new IllegalArgumentException(code);
            };
            throw error.get();
        }

        @PostMapping("/body")
        String body(@Valid @RequestBody NameBody body) {
            return "ok";
        }

        @GetMapping("/items/{id}")
        String item(@PathVariable UUID id) {
            return "ok";
        }

        @GetMapping("/search")
        String search(@RequestParam String q) {
            return "ok";
        }

        @GetMapping("/concurrent")
        String concurrent() {
            throw new ObjectOptimisticLockingFailureException("User", UUID.randomUUID());
        }

        @GetMapping("/bug")
        String bug() {
            throw new IllegalStateException("database password is secret123");
        }
    }

    @Autowired
    private MockMvc mvc;

    /** The parts every error response must have, with the agreed values. */
    private static void assertShape(ResultActions result, int status, String code, String path) throws Exception {
        result.andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.error").value(code))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.path").value(path))
                .andExpect(jsonPath("$.timestamp").value("2026-12-25T10:00:00Z"))
                .andExpect(jsonPath("$.details").isArray())
                .andExpect(jsonPath("$.length()").value(6));
    }

    @ParameterizedTest(name = "{0} -> {1} {2}")
    @CsvSource({
            "not-found,       404, NOT_FOUND",
            "conflict,        409, CONFLICT",
            "forbidden,       403, ACCESS_DENIED",
            "pending,         403, ACCOUNT_PENDING",
            "unauthenticated, 401, UNAUTHENTICATED",
            "refresh,         401, INVALID_REFRESH_TOKEN",
            "reset,           400, INVALID_TOKEN"
    })
    void eachApiExceptionGivesItsAgreedStatusAndCode(String which, int status, String code) throws Exception {
        assertShape(mvc.perform(get("/test/api/" + which)), status, code, "/test/api/" + which);
    }

    @Test
    void notFoundKeepsTheMessageItWasGiven() throws Exception {
        mvc.perform(get("/test/api/not-found"))
                .andExpect(jsonPath("$.message").value("Address not found."))
                .andExpect(jsonPath("$.details").isEmpty());
    }

    @Test
    void invalidBodyListsTheField() throws Exception {
        var result = mvc.perform(post("/test/body").contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"\"}"));
        assertShape(result, 400, "VALIDATION_FAILED", "/test/body");
        result.andExpect(jsonPath("$.details[0].field").value("name"))
                .andExpect(jsonPath("$.details[0].message").value("is required"));
    }

    @Test
    void wrongTypeInTheUrlIsAValidationError() throws Exception {
        var result = mvc.perform(get("/test/items/not-a-uuid"));
        assertShape(result, 400, "VALIDATION_FAILED", "/test/items/not-a-uuid");
        result.andExpect(jsonPath("$.details[0].field").value("id"))
                .andExpect(jsonPath("$.details[0].message").value("has an invalid value"));
    }

    @Test
    void missingRequestParameterIsAValidationError() throws Exception {
        assertShape(mvc.perform(get("/test/search")), 400, "VALIDATION_FAILED", "/test/search");
    }

    @Test
    void concurrentChangeIsAConflict() throws Exception {
        assertShape(mvc.perform(get("/test/concurrent")), 409, "CONFLICT", "/test/concurrent");
    }

    @Test
    void unknownUrlIsNotFound() throws Exception {
        assertShape(mvc.perform(get("/no/such/endpoint")), 404, "NOT_FOUND", "/no/such/endpoint");
    }

    @Test
    void wrongHttpMethodKeepsItsStatus() throws Exception {
        assertShape(mvc.perform(delete("/test/search")), 405, "METHOD_NOT_ALLOWED", "/test/search");
    }

    @Test
    void wrongContentTypeKeepsItsStatus() throws Exception {
        assertShape(mvc.perform(post("/test/body").contentType(MediaType.TEXT_PLAIN).content("name")),
                415, "UNSUPPORTED_MEDIA_TYPE", "/test/body");
    }

    @Test
    void unexpectedErrorIs500WithoutAnyDetails() throws Exception {
        var result = mvc.perform(get("/test/bug"));
        assertShape(result, 500, "INTERNAL_ERROR", "/test/bug");
        // Nothing from the exception reaches the client: no message, no class name, no stack trace
        result.andExpect(content().string(not(containsString("secret123"))))
                .andExpect(content().string(not(containsString("IllegalStateException"))))
                .andExpect(content().string(not(containsString("at com.foodsphere"))));
    }
}
