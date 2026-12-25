package com.foodsphere.user.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.foodsphere.user.common.ClockConfig;
import java.time.Clock;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** Verifies issue #32 / NFR-SEC-06: the service refuses to start without a strong enough JWT_SECRET. */
class JwtPropertiesTest {

    private static final String THIRTY_TWO_BYTES = "0123456789abcdef0123456789abcdef";

    /** Starts only the JWT beans, as the real application would, without a database. */
    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withUserConfiguration(JwtConfig.class, ClockConfig.class, JwtService.class);

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsMissingSecret(String secret) {
        assertThatThrownBy(() -> properties(secret))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("JWT_SECRET is not set");
    }

    @Test
    void rejectsSecretShorterThan32Bytes() {
        assertThatThrownBy(() -> properties(THIRTY_TWO_BYTES.substring(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least 32 bytes, but it is 31");
    }

    @Test
    void acceptsSecretOfExactly32Bytes() {
        assertThat(properties(THIRTY_TWO_BYTES).secret()).isEqualTo(THIRTY_TWO_BYTES);
    }

    @Test
    void countsBytesNotCharacters() {
        // 11 Sinhala letters are 11 characters but 33 bytes in UTF-8: long enough.
        assertThat(properties("ශශශශශශශශශශශ").secret()).hasSize(11);
    }

    @Test
    void neverPrintsTheSecret() {
        assertThat(properties(THIRTY_TWO_BYTES).toString()).doesNotContain(THIRTY_TWO_BYTES).contains("****");
    }

    @Test
    void applicationFailsToStartWithoutSecret() {
        context.run(started -> assertThat(started).hasFailed()
                .getFailure().rootCause().hasMessageContaining("JWT_SECRET is not set"));
    }

    @Test
    void applicationFailsToStartWithShortSecret() {
        context.withPropertyValues("foodsphere.jwt.secret=too-short")
                .run(started -> assertThat(started).hasFailed()
                        .getFailure().rootCause().hasMessageContaining("at least 32 bytes"));
    }

    @Test
    void applicationStartsWithSecretAndUsesTheAgreedDefaults() {
        context.withPropertyValues("foodsphere.jwt.secret=" + THIRTY_TWO_BYTES)
                .run(started -> {
                    assertThat(started).hasNotFailed().hasSingleBean(JwtService.class).hasSingleBean(Clock.class);
                    JwtProperties properties = started.getBean(JwtProperties.class);
                    assertThat(properties.issuer()).isEqualTo("foodsphere-user-service");
                    assertThat(properties.accessTokenTtl()).isEqualTo(Duration.ofMinutes(15));
                    assertThat(properties.clockSkew()).isEqualTo(Duration.ofSeconds(30));
                });
    }

    private static JwtProperties properties(String secret) {
        return new JwtProperties(secret, "foodsphere-user-service", Duration.ofMinutes(15), Duration.ofSeconds(30));
    }
}
