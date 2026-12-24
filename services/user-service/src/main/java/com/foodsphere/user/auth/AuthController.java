package com.foodsphere.user.auth;

import com.foodsphere.user.account.UserSummary;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public sign-up and sign-in endpoints (agreement §4). Kept thin: it checks the input with
 * {@code @Valid} and hands over to a service. Errors become JSON in
 * {@link com.foodsphere.user.common.GlobalExceptionHandler}.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final RegistrationService registrationService;

    public AuthController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    /** {@code 201} with the new customer's summary; {@code 400} or {@code 409} otherwise. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserSummary register(@Valid @RequestBody RegisterRequest request) {
        return registrationService.registerCustomer(request);
    }
}
