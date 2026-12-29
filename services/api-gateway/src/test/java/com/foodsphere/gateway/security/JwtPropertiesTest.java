package com.foodsphere.gateway.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class JwtPropertiesTest {

    private static final Duration SKEW = Duration.ofSeconds(30);

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "only-31-bytes-long-0123456789ab"})
    void missingOrShortSecretStopsStartUp(String secret) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JwtProperties(secret, "issuer", SKEW))
                .withMessageContaining("JWT_SECRET");
    }

    @Test
    void blankIssuerOrNegativeSkewIsRefused() {
        String secret = "x".repeat(32);
        assertThatIllegalArgumentException().isThrownBy(() -> new JwtProperties(secret, " ", SKEW));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JwtProperties(secret, "issuer", Duration.ofSeconds(-1)));
    }

    @Test
    void secretIsNeverPrinted() {
        String secret = "very-secret-value-0123456789abcdef";
        assertThat(new JwtProperties(secret, "issuer", SKEW).toString()).doesNotContain(secret);
    }
}
