package com.foodsphere.user.common;

import com.foodsphere.user.common.ApiError.FieldDetail;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Turns every exception into the shared error JSON ({@link ApiError}, agreement §6), so the app
 * always gets the same shape: {@code status, error, message, path, timestamp, details}.
 *
 * <p>Started in issue #33 (Ridmal) with {@link ApiException} and {@code VALIDATION_FAILED};
 * completed in issue #39 (Dilumi). Spring checks the most specific handler first, so the
 * catch-all {@link #handleEverythingElse} only sees what no other method handles.
 *
 * <p>Spring Security's 401 and 403 have the same format: refused by the security rules, they are
 * written by {@link JsonSecurityErrorHandler}; refused inside a controller, for example by
 * {@code @PreAuthorize}, they arrive here (issue #38).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    static final String VALIDATION_FAILED = "VALIDATION_FAILED";
    static final String INTERNAL_ERROR = "INTERNAL_ERROR";

    private final Clock clock;

    public GlobalExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    /** Errors the code throws on purpose: the exception already knows its status and code. */
    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiError> handleApiException(ApiException ex, HttpServletRequest request) {
        return respond(ex.getStatus(), ex.getCode(), ex.getMessage(), request, List.of());
    }

    /** A {@code @Valid} request body broke the input rules: list every bad field. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> handleInvalidBody(MethodArgumentNotValidException ex,
                                               HttpServletRequest request) {
        List<FieldDetail> details = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldDetail(error.getField(), error.getDefaultMessage()))
                // Sorted, so the same bad input always gives the same response
                .sorted(Comparator.comparing(FieldDetail::field).thenComparing(FieldDetail::message))
                .toList();
        return respond(HttpStatus.BAD_REQUEST, VALIDATION_FAILED,
                "Some fields are not valid.", request, details);
    }

    /**
     * The body is missing or is not JSON. The parser's own message is not sent back:
     * it can quote the input and names internal classes.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException ex,
                                                  HttpServletRequest request) {
        return respond(HttpStatus.BAD_REQUEST, VALIDATION_FAILED,
                "The request body is missing or is not valid JSON.", request, List.of());
    }

    /**
     * A value in the URL has the wrong type, such as {@code /addresses/abc} where an id
     * (a UUID) is expected. Named as a field, like other input errors.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiError> handleWrongType(MethodArgumentTypeMismatchException ex,
                                             HttpServletRequest request) {
        return respond(HttpStatus.BAD_REQUEST, VALIDATION_FAILED, "Some fields are not valid.", request,
                List.of(new FieldDetail(ex.getName(), "has an invalid value")));
    }

    /**
     * Two people changed the same row at the same moment: the {@code version} column caught it
     * (optimistic locking). The second one should reload and try again.
     */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<ApiError> handleConcurrentChange(OptimisticLockingFailureException ex,
                                                    HttpServletRequest request) {
        return respond(HttpStatus.CONFLICT, ConflictException.CODE,
                "Someone else changed this at the same time. Reload and try again.", request, List.of());
    }

    /**
     * {@code @PreAuthorize} refused a signed-in user inside a controller. Without this method the
     * catch-all below would turn it into a 500 (noted by Ridmal on #58).
     */
    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        return handleApiException(
                SecurityErrors.deniedFor(SecurityContextHolder.getContext().getAuthentication()), request);
    }

    /** Spring Security found no valid sign-in inside a controller: {@code 401 UNAUTHENTICATED}. */
    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ApiError> handleUnauthenticated(AuthenticationException ex, HttpServletRequest request) {
        return handleApiException(new UnauthenticatedException(), request);
    }

    /**
     * Everything else.
     *
     * <ul>
     *   <li>Spring's own web errors (unknown URL, wrong HTTP method, missing parameter...) already
     *       know their status: they keep it, with a code that matches it.</li>
     *   <li>Anything else is a bug: {@code 500 INTERNAL_ERROR}. The details go to the log only;
     *       the response never shows a stack trace or an exception message (NFR-SEC-05).</li>
     * </ul>
     */
    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> handleEverythingElse(Exception ex, HttpServletRequest request) {
        if (ex instanceof ErrorResponse springError) {
            HttpStatusCode status = springError.getStatusCode();
            if (status.is4xxClientError()) {
                log.debug("{} {} -> {}: {}", request.getMethod(), request.getRequestURI(),
                        status.value(), ex.getMessage());
                return respond(status, codeFor(status), messageFor(status), request, List.of());
            }
        }
        log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, INTERNAL_ERROR,
                "Something went wrong on our side. Please try again later.", request, List.of());
    }

    /** The agreed code for a status, or the status's own name for the few §6 does not list. */
    static String codeFor(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> VALIDATION_FAILED;
            case 401 -> UnauthenticatedException.CODE;
            case 403 -> ForbiddenException.CODE;
            case 404 -> NotFoundException.CODE;
            case 409 -> ConflictException.CODE;
            default -> {
                HttpStatus known = HttpStatus.resolve(status.value());
                yield known != null ? known.name() : "HTTP_" + status.value();   // e.g. METHOD_NOT_ALLOWED
            }
        };
    }

    private static String messageFor(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> "The request is not valid.";
            case 404 -> "Nothing was found at this address.";
            case 405 -> "This address does not support that HTTP method.";
            case 415 -> "Send the body as JSON (Content-Type: application/json).";
            default -> "The request could not be handled.";
        };
    }

    private ResponseEntity<ApiError> respond(HttpStatusCode status, String code, String message,
                                             HttpServletRequest request, List<FieldDetail> details) {
        var body = new ApiError(status.value(), code, message, request.getRequestURI(),
                Instant.now(clock), details);
        return ResponseEntity.status(status).body(body);
    }
}
