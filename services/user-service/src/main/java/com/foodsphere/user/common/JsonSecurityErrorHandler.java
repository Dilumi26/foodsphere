package com.foodsphere.user.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import tools.jackson.databind.json.JsonMapper;

/**
 * Spring Security's own {@code 401} and {@code 403}, in the shared error format (agreement §6).
 *
 * <p>The security rules refuse a request before any controller runs, so
 * {@link GlobalExceptionHandler} never sees it; this class writes the same JSON instead.
 */
class JsonSecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final JsonMapper json;
    private final Clock clock;

    JsonSecurityErrorHandler(JsonMapper json, Clock clock) {
        this.json = json;
        this.clock = clock;
    }

    /** Not signed in, or the token is missing, expired or invalid: {@code 401 UNAUTHENTICATED}. */
    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException ex) throws IOException {
        // HTTP requires a 401 to say how to sign in (RFC 9110 §11.6.1)
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        write(request, response, new UnauthenticatedException());
    }

    /** Signed in, but not allowed: {@code 403}, with the code {@link SecurityErrors} picks. */
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException ex) throws IOException {
        write(request, response, SecurityErrors.deniedFor(SecurityContextHolder.getContext().getAuthentication()));
    }

    private void write(HttpServletRequest request, HttpServletResponse response, ApiException error)
            throws IOException {
        var body = new ApiError(error.getStatus().value(), error.getCode(), error.getMessage(),
                request.getRequestURI(), Instant.now(clock), List.of());
        response.setStatus(error.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        json.writeValue(response.getOutputStream(), body);
    }
}
