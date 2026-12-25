package com.foodsphere.user.common;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The clock the whole service takes the time from: token times, error timestamps, expiry checks.
 *
 * <p>Code asks this bean for the time instead of calling {@code Instant.now()}, so tests can pass
 * a fixed clock and check times exactly. It lives in {@code common} because every package uses it
 * (moved from {@code jwt.JwtConfig} in issue #39).
 */
@Configuration(proxyBeanMethods = false)
public class ClockConfig {

    /** The real clock, in UTC. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
