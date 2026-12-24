package com.foodsphere.user.common;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Password hashing with BCrypt (FR-USR-05). Registration, login and password change all use this bean,
 * so every password goes through the same algorithm and cost.
 */
@Configuration(proxyBeanMethods = false)
public class PasswordConfig {

    /**
     * Cost 10: each hash takes about 0.1 s, which is slow for someone guessing millions of
     * passwords but unnoticeable at sign-in. BCrypt stores the cost and a random salt inside the
     * hash ({@code $2a$10$...}), so the cost can be raised later without breaking old hashes.
     */
    static final int BCRYPT_COST = 10;

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(BCRYPT_COST);
    }
}
