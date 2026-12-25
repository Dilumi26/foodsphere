package com.foodsphere.user.auth;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.User;
import com.foodsphere.user.account.UserRepository;
import com.foodsphere.user.jwt.AccessToken;
import com.foodsphere.user.jwt.JwtService;
import com.foodsphere.user.token.IssuedRefreshToken;
import com.foodsphere.user.token.RefreshTokenService;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Sign-in with email and password (FR-USR-06, agreement §2 status table). */
@Service
public class LoginService {

    private static final Logger log = LoggerFactory.getLogger(LoginService.class);

    /** BCrypt reads at most 72 bytes; Spring's encoder throws for more. */
    static final int BCRYPT_MAX_BYTES = 72;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokens;

    /**
     * A real BCrypt hash of a random value nobody knows. When there is no hash to check (unknown
     * email, deleted account), the password is checked against this instead, so every attempt does
     * the same slow work and takes the same time.
     */
    private final String dummyHash;

    public LoginService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService,
                        RefreshTokenService refreshTokens) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokens = refreshTokens;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * Checks the email and password, then issues an access token and a refresh token.
     *
     * @throws InvalidCredentialsException wrong email, wrong password or a deleted account
     * @throws AccountSuspendedException   right password, but the account is suspended
     */
    @Transactional
    public TokenResponse login(LoginRequest request) {
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        User user = users.findByEmail(email).orElse(null);

        // 1. The password, always checked first and always with one BCrypt run
        String storedHash = user == null || user.getStatus() == AccountStatus.DELETED
                ? null
                : user.getPasswordHash();
        if (!passwordMatches(request.password(), storedHash)) {
            throw new InvalidCredentialsException();
        }

        // 2. Only now the status: telling a stranger "suspended" would reveal that the account exists
        if (user.getStatus() == AccountStatus.SUSPENDED) {
            throw new AccountSuspendedException();
        }

        // 3. ACTIVE, PENDING_APPROVAL and REJECTED may sign in; the token carries the status,
        //    so other endpoints can limit what pending or rejected accounts do
        AccessToken accessToken = jwtService.createAccessToken(user.getId(), user.getRole(), user.getStatus());
        IssuedRefreshToken refreshToken = refreshTokens.issue(user.getId());

        log.info("User {} signed in", user.getId());
        return TokenResponse.of(accessToken, refreshToken, user);
    }

    /**
     * Exactly one BCrypt check on every path. With no usable hash, or a password BCrypt cannot
     * take, the check runs against {@link #dummyHash} and the answer is always "no".
     */
    private boolean passwordMatches(String password, String storedHash) {
        boolean usable = storedHash != null
                && password.getBytes(StandardCharsets.UTF_8).length <= BCRYPT_MAX_BYTES;
        boolean matches = usable
                ? passwordEncoder.matches(password, storedHash)
                : passwordEncoder.matches("not-the-password", dummyHash);
        return usable && matches;
    }
}
