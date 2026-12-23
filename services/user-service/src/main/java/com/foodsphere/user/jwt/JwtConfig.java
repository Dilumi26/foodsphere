package com.foodsphere.user.jwt;

import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Registers {@link JwtProperties} and the clock that token times are taken from. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(JwtProperties.class)
class JwtConfig {

    /**
     * The real clock, in UTC. Code asks this bean for the time instead of calling
     * {@code Instant.now()}, so tests can pass a fixed clock and check expiry exactly.
     */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
