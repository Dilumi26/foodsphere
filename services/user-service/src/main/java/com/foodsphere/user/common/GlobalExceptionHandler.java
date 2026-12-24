package com.foodsphere.user.common;

import com.foodsphere.user.common.ApiError.FieldDetail;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Turns exceptions into the shared error JSON ({@link ApiError}, agreement §6).
 *
 * <p>Started in issue #33 with what registration needs: {@link ApiException} (such as
 * {@code 409 EMAIL_TAKEN}) and {@code 400 VALIDATION_FAILED}. Issue #39 adds the remaining
 * codes, {@code 500 INTERNAL_ERROR} and Spring Security's 401 and 403.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    static final String VALIDATION_FAILED = "VALIDATION_FAILED";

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

    private ResponseEntity<ApiError> respond(HttpStatus status, String code, String message,
                                             HttpServletRequest request, List<FieldDetail> details) {
        var body = new ApiError(status.value(), code, message, request.getRequestURI(),
                Instant.now(clock), details);
        return ResponseEntity.status(status).body(body);
    }
}
