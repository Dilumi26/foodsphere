package com.foodsphere.user.auth;

import com.foodsphere.user.account.UserSummary;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
    private final LoginService loginService;

    public AuthController(RegistrationService registrationService, LoginService loginService) {
        this.registrationService = registrationService;
        this.loginService = loginService;
    }

    /** {@code 201} with the new customer's summary; {@code 400} or {@code 409} otherwise. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserSummary register(@Valid @RequestBody RegisterRequest request) {
        return registrationService.registerCustomer(request);
    }

    /**
     * {@code 201} with a {@code PENDING_APPROVAL} account: the owner can sign in, but an admin has
     * to approve the application first.
     */
    @PostMapping("/register/restaurant-owner")
    @ResponseStatus(HttpStatus.CREATED)
    public UserSummary registerRestaurantOwner(@Valid @RequestBody RegisterOwnerRequest request) {
        return registrationService.registerRestaurantOwner(request);
    }

    /** The same for a driver; the summary also has the {@code driverProfile}. */
    @PostMapping("/register/driver")
    @ResponseStatus(HttpStatus.CREATED)
    public UserSummary registerDriver(@Valid @RequestBody RegisterDriverRequest request) {
        return registrationService.registerDriver(request);
    }

    /**
     * {@code 200} with an access token and a refresh token; {@code 401 INVALID_CREDENTIALS} or
     * {@code 403 ACCOUNT_SUSPENDED} otherwise.
     *
     * <p>{@code Cache-Control: no-store} keeps browsers and proxies from saving the tokens
     * (OAuth 2.0, RFC 6749 §5.1).
     */
    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(loginService.login(request));
    }
}
