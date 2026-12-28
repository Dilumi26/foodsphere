package com.foodsphere.user.jwt;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Registers {@link JwtProperties}. The clock that token times come from is in
 * {@link com.foodsphere.user.common.ClockConfig}, shared by every package.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(JwtProperties.class)
class JwtConfig {
}
