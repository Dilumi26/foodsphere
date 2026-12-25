package com.foodsphere.user.token;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings under {@code foodsphere.refresh-token} in application.yml.
 *
 * @param ttl how long a refresh token works: 7 days (agreement Q6, ADR 0013)
 */
@ConfigurationProperties("foodsphere.refresh-token")
public record RefreshTokenProperties(@DefaultValue("7d") Duration ttl) {

    public RefreshTokenProperties {
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("foodsphere.refresh-token.ttl must be positive, but it is " + ttl);
        }
    }
}
