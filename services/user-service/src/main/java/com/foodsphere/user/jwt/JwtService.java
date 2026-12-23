package com.foodsphere.user.jwt;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

/**
 * Creates and checks access tokens (ADR 0013, agreement §5).
 *
 * <p>A token is a JWT signed with HS256 using {@code JWT_SECRET}. It carries only
 * {@code iss}, {@code sub} (user id), {@code role}, {@code status}, {@code iat}, {@code exp} and
 * {@code jti}: no email, phone or name, because anyone holding a token can read it.
 *
 * <p>Only user-service creates tokens. The gateway and the other services check them with the
 * same library (Spring Security's Nimbus support), so both sides agree on the format.
 */
@Service
public class JwtService {

    /** Custom claim names. Changing them means changing the gateway and every service too (agreement §5). */
    static final String ROLE_CLAIM = "role";
    static final String STATUS_CLAIM = "status";

    private static final MacAlgorithm ALGORITHM = MacAlgorithm.HS256;

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final JwtProperties properties;
    private final Clock clock;

    public JwtService(JwtProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;

        SecretKey key = new SecretKeySpec(properties.secret().getBytes(UTF_8), "HmacSHA256");
        this.encoder = NimbusJwtEncoder.withSecretKey(key).algorithm(ALGORITHM).build();

        // macAlgorithm(HS256): a token signed any other way, including "alg": "none", is rejected.
        NimbusJwtDecoder nimbusDecoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(ALGORITHM).build();
        nimbusDecoder.setJwtValidator(validator(properties, clock));
        this.decoder = nimbusDecoder;
    }

    /**
     * Creates a signed access token for a user who has just signed in or refreshed.
     *
     * @param userId the user's id, which becomes {@code sub}
     * @param role   the user's role
     * @param status the user's account status now
     */
    public AccessToken createAccessToken(UUID userId, Role role, AccountStatus status) {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(status, "status");

        // JWT times are whole seconds; dropping the fraction here makes expiresIn exactly 900.
        Instant issuedAt = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = issuedAt.plus(properties.accessTokenTtl());

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .subject(userId.toString())
                .claim(ROLE_CLAIM, role.name())
                .claim(STATUS_CLAIM, status.name())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .id(UUID.randomUUID().toString())
                .build();
        JwsHeader header = JwsHeader.with(ALGORITHM).type("JWT").build();

        String value = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AccessToken(value, issuedAt, expiresAt);
    }

    /**
     * Checks a token's signature, expiry, issuer and claims, and returns what it says.
     *
     * @param token the JWT, without the {@code Bearer } prefix
     * @throws InvalidTokenException if any check fails; the reason is kept as the cause, for logs only
     */
    public VerifiedToken verify(String token) {
        if (token == null || token.isBlank()) {
            throw new InvalidTokenException();
        }

        Jwt jwt;
        try {
            jwt = decoder.decode(token);
        } catch (JwtException e) {
            throw new InvalidTokenException(e);
        }

        // A correctly signed token can still hold values this code does not know, for example a
        // role added later. Refuse it rather than guess.
        try {
            return new VerifiedToken(
                    UUID.fromString(jwt.getSubject()),
                    Role.valueOf(jwt.getClaimAsString(ROLE_CLAIM)),
                    AccountStatus.valueOf(jwt.getClaimAsString(STATUS_CLAIM)),
                    jwt.getId(),
                    jwt.getIssuedAt(),
                    jwt.getExpiresAt());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new InvalidTokenException(e);
        }
    }

    /** Every check a token must pass after its signature is verified. */
    private static DelegatingOAuth2TokenValidator<Jwt> validator(JwtProperties properties, Clock clock) {
        // exp must be present and not passed (allowing clockSkew); we never issue nbf, so it may be absent.
        JwtTimestampValidator timestamps = new JwtTimestampValidator(properties.clockSkew());
        timestamps.setClock(clock);
        timestamps.setAllowEmptyExpiryClaim(false);
        timestamps.setAllowEmptyNotBeforeClaim(true);

        return new DelegatingOAuth2TokenValidator<>(
                timestamps,
                new JwtIssuerValidator(properties.issuer()),
                present(JwtClaimNames.SUB),
                present(JwtClaimNames.JTI),
                present(JwtClaimNames.IAT),
                present(ROLE_CLAIM),
                present(STATUS_CLAIM));
    }

    private static JwtClaimValidator<Object> present(String claim) {
        return new JwtClaimValidator<>(claim, Objects::nonNull);
    }
}
