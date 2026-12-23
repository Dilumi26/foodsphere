package com.foodsphere.user.jwt;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.foodsphere.user.account.AccountStatus;
import com.foodsphere.user.account.Role;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Verifies issue #32: token contents (agreement §5) and every rejection case in ADR 0013. */
class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-0123456789abcdefghijklmnopqrstuv";
    private static final String ISSUER = "foodsphere-user-service";
    private static final Instant NOW = Instant.parse("2026-12-23T10:00:00Z");
    private static final UUID USER_ID = UUID.fromString("3f6c0b9e-2d1a-4c55-9a51-6b1c2f7e8a10");

    private final JwtService service = serviceAt(NOW);

    @Nested
    class Creating {

        @Test
        void tokenCarriesExactlyTheAgreedClaims() throws ParseException {
            AccessToken token = service.createAccessToken(USER_ID, Role.DRIVER, AccountStatus.PENDING_APPROVAL);

            SignedJWT jwt = SignedJWT.parse(token.value());
            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            assertThat(jwt.getHeader().getAlgorithm()).isEqualTo(JWSAlgorithm.HS256);
            assertThat(claims.getIssuer()).isEqualTo(ISSUER);
            assertThat(claims.getSubject()).isEqualTo(USER_ID.toString());
            assertThat(claims.getStringClaim("role")).isEqualTo("DRIVER");
            assertThat(claims.getStringClaim("status")).isEqualTo("PENDING_APPROVAL");
            assertThat(claims.getIssueTime().toInstant()).isEqualTo(NOW);
            assertThat(claims.getExpirationTime().toInstant()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
            assertThat(claims.getJWTID()).isNotBlank();
            // No personal data: anyone holding a token can read it (agreement §5).
            assertThat(claims.getClaims().keySet())
                    .containsExactlyInAnyOrder("iss", "sub", "role", "status", "iat", "exp", "jti");
        }

        @Test
        void expiresInFifteenMinutes() {
            AccessToken token = service.createAccessToken(USER_ID, Role.CUSTOMER, AccountStatus.ACTIVE);

            assertThat(token.expiresInSeconds()).isEqualTo(900);
            assertThat(token.expiresAt()).isEqualTo(NOW.plusSeconds(900));
        }

        @Test
        void lifetimeIsConfigurable() {
            var properties = new JwtProperties(SECRET, ISSUER, Duration.ofMinutes(5), Duration.ofSeconds(30));
            var fiveMinutes = new JwtService(properties, fixedClock(NOW));

            assertThat(fiveMinutes.createAccessToken(USER_ID, Role.CUSTOMER, AccountStatus.ACTIVE).expiresInSeconds())
                    .isEqualTo(300);
        }

        @Test
        void everyTokenGetsItsOwnId() {
            AccessToken first = service.createAccessToken(USER_ID, Role.CUSTOMER, AccountStatus.ACTIVE);
            AccessToken second = service.createAccessToken(USER_ID, Role.CUSTOMER, AccountStatus.ACTIVE);

            assertThat(service.verify(first.value()).tokenId()).isNotEqualTo(service.verify(second.value()).tokenId());
        }

        @Test
        void neverPrintsTheTokenValue() {
            AccessToken token = service.createAccessToken(USER_ID, Role.CUSTOMER, AccountStatus.ACTIVE);

            assertThat(token.toString()).doesNotContain(token.value()).contains("****");
        }
    }

    @Nested
    class Verifying {

        @Test
        void acceptsItsOwnTokenAndReturnsTheCaller() {
            AccessToken token = service.createAccessToken(USER_ID, Role.ADMIN, AccountStatus.ACTIVE);

            VerifiedToken verified = service.verify(token.value());

            assertThat(verified.userId()).isEqualTo(USER_ID);
            assertThat(verified.role()).isEqualTo(Role.ADMIN);
            assertThat(verified.status()).isEqualTo(AccountStatus.ACTIVE);
            assertThat(verified.issuedAt()).isEqualTo(token.issuedAt());
            assertThat(verified.expiresAt()).isEqualTo(token.expiresAt());
        }

        @Test
        void rejectsTokenSignedWithAnotherSecret() {
            var otherSecret = new JwtProperties("another-secret-0123456789abcdefghijklmnopqrstuvw", ISSUER,
                    Duration.ofMinutes(15), Duration.ofSeconds(30));
            String forged = new JwtService(otherSecret, fixedClock(NOW))
                    .createAccessToken(USER_ID, Role.ADMIN, AccountStatus.ACTIVE).value();

            assertRejected(forged);
        }

        @Test
        void rejectsTokenWhosePayloadWasChanged() {
            // A customer edits the middle part of their own token to say ADMIN, keeping the old signature.
            String[] parts = service.createAccessToken(USER_ID, Role.CUSTOMER, AccountStatus.ACTIVE).value().split("\\.");
            String payload = new String(Base64.getUrlDecoder().decode(parts[1]), UTF_8)
                    .replace("\"CUSTOMER\"", "\"ADMIN\"");
            String tampered = parts[0] + "." + Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(payload.getBytes(UTF_8)) + "." + parts[2];

            assertRejected(tampered);
        }

        @Test
        void rejectsUnsignedToken() {
            // "alg": "none": a well-known attack on libraries that trust the header.
            String unsigned = new PlainJWT(validClaims().build()).serialize();

            assertRejected(unsigned);
        }

        @Test
        void acceptsTokenJustBeforeExpiryWithinClockSkew() {
            String token = service.createAccessToken(USER_ID, Role.CUSTOMER, AccountStatus.ACTIVE).value();

            // 15 minutes + 29 seconds later: expired by 29 s, but within the 30 s skew.
            JwtService later = serviceAt(NOW.plus(Duration.ofMinutes(15)).plusSeconds(29));

            assertThat(later.verify(token).userId()).isEqualTo(USER_ID);
        }

        @Test
        void rejectsExpiredToken() {
            String token = service.createAccessToken(USER_ID, Role.CUSTOMER, AccountStatus.ACTIVE).value();

            // 15 minutes + 31 seconds later: past expiry and past the 30 s skew.
            assertRejected(serviceAt(NOW.plus(Duration.ofMinutes(15)).plusSeconds(31)), token);
        }

        @Test
        void rejectsTokenFromAnotherIssuer() {
            // Same secret, different iss: a token meant for some other system.
            var otherIssuer = new JwtProperties(SECRET, "someone-else", Duration.ofMinutes(15), Duration.ofSeconds(30));
            String token = new JwtService(otherIssuer, fixedClock(NOW))
                    .createAccessToken(USER_ID, Role.CUSTOMER, AccountStatus.ACTIVE).value();

            assertRejected(token);
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"   ", "not-a-token", "a.b.c", "eyJhbGciOiJIUzI1NiJ9.e30"})
        void rejectsMalformedToken(String token) {
            assertRejected(token);
        }

        @Test
        void rejectsCorrectlySignedTokenWithoutExpiry() {
            assertRejected(sign(validClaims().expirationTime(null)));
        }

        @Test
        void rejectsCorrectlySignedTokenWithUnknownRole() {
            assertRejected(sign(validClaims().claim("role", "SUPERUSER")));
        }

        @Test
        void rejectsCorrectlySignedTokenWithoutRole() {
            assertRejected(sign(validClaims().claim("role", null)));
        }

        @Test
        void rejectsCorrectlySignedTokenWhoseSubjectIsNotAUserId() {
            assertRejected(sign(validClaims().subject("admin@example.com")));
        }

        @Test
        void rejectsCorrectlySignedTokenWithoutId() {
            assertRejected(sign(validClaims().jwtID(null)));
        }

        @Test
        void doesNotSayWhyATokenWasRejected() {
            assertThatThrownBy(() -> service.verify("not-a-token"))
                    .hasMessage("Access token is invalid or expired");
        }
    }

    // --- helpers ---------------------------------------------------------------------------

    private static JwtService serviceAt(Instant now) {
        var properties = new JwtProperties(SECRET, ISSUER, Duration.ofMinutes(15), Duration.ofSeconds(30));
        return new JwtService(properties, fixedClock(now));
    }

    private static Clock fixedClock(Instant now) {
        return Clock.fixed(now, ZoneOffset.UTC);
    }

    /** Claims that would pass every check; each test breaks exactly one thing. */
    private static JWTClaimsSet.Builder validClaims() {
        return new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .subject(USER_ID.toString())
                .claim("role", "CUSTOMER")
                .claim("status", "ACTIVE")
                .issueTime(Date.from(NOW))
                .expirationTime(Date.from(NOW.plus(Duration.ofMinutes(15))))
                .jwtID(UUID.randomUUID().toString());
    }

    /** Signs claims with the real secret, as only someone who knows it could. */
    private static String sign(JWTClaimsSet.Builder claims) {
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims.build());
            jwt.sign(new MACSigner(SECRET.getBytes(UTF_8)));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    private void assertRejected(String token) {
        assertRejected(service, token);
    }

    private static void assertRejected(JwtService checker, String token) {
        assertThatThrownBy(() -> checker.verify(token)).isInstanceOf(InvalidTokenException.class);
    }
}
