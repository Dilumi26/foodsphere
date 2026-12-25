package com.foodsphere.user.token;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Refresh tokens (FR-USR-06, NFR-SEC-02, ADR 0013, agreement §3 {@code refresh_tokens}).
 *
 * <p>Issue #34 (login) adds {@link #issue(UUID)}. Issue #35 (Dilumi) adds rotation, sign-out and
 * reuse detection here, using {@link #issue(UUID, UUID)} to keep a family and {@link #hash(String)}
 * to look a presented token up.
 */
@Service
@EnableConfigurationProperties(RefreshTokenProperties.class)
public class RefreshTokenService {

    /** 48 random bytes = 384 bits, which Base64URL writes as exactly 64 characters. */
    static final int TOKEN_BYTES = 48;

    private static final Base64.Encoder BASE64URL = Base64.getUrlEncoder().withoutPadding();
    private static final HexFormat HEX = HexFormat.of();

    private final RefreshTokenRepository refreshTokens;
    private final RefreshTokenProperties properties;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public RefreshTokenService(RefreshTokenRepository refreshTokens, RefreshTokenProperties properties,
                               Clock clock) {
        this.refreshTokens = refreshTokens;
        this.properties = properties;
        this.clock = clock;
    }

    /** A token that starts a new family: one sign-in = one family. */
    @Transactional
    public IssuedRefreshToken issue(UUID userId) {
        return issue(userId, UUID.randomUUID());
    }

    /** A token in an existing family (rotation, issue #35). */
    @Transactional
    public IssuedRefreshToken issue(UUID userId, UUID familyId) {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        String value = BASE64URL.encodeToString(bytes);

        Instant expiresAt = clock.instant().truncatedTo(ChronoUnit.SECONDS).plus(properties.ttl());
        refreshTokens.save(new RefreshToken(userId, hash(value), familyId, expiresAt));
        return new IssuedRefreshToken(value, expiresAt);
    }

    /**
     * SHA-256 of the token as 64 lower-case hex characters: what {@code token_hash} stores.
     *
     * <p>A fast hash is enough here, unlike passwords: the token is 384 random bits, so there is
     * nothing to guess, and the lookup by hash must be quick.
     */
    public static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HEX.formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java runtime has SHA-256", e);
        }
    }
}
