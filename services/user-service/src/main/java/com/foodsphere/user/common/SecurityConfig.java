package com.foodsphere.user.common;

import com.foodsphere.user.jwt.JwtService;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import tools.jackson.databind.json.JsonMapper;

/**
 * Who may call what in user-service (issue #38, agreement §2 and §5).
 *
 * <ul>
 *   <li><b>Public, no token:</b> {@code /api/v1/auth/**} except sign-out, and the health check.
 *       The same list as the gateway.</li>
 *   <li><b>Any signed-in account, even one waiting for approval:</b> sign-out, and reading
 *       {@code GET /api/v1/users/me}.</li>
 *   <li><b>Everything else:</b> an {@code ACTIVE} account. Pending and rejected accounts get
 *       {@code 403 ACCOUNT_PENDING}.</li>
 *   <li><b>Roles:</b> on the endpoint itself, e.g. {@code @PreAuthorize("hasRole('ADMIN')")}
 *       ({@link EnableMethodSecurity}).</li>
 * </ul>
 *
 * <p>Anything not listed needs an active account, so a new endpoint is protected until someone
 * opens it on purpose.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService, JsonMapper json,
                                            Clock clock) throws Exception {
        var errors = new JsonSecurityErrorHandler(json, clock);
        return http
                .addFilterBefore(new AccessTokenFilter(jwtService), AnonymousAuthenticationFilter.class)
                .authorizeHttpRequests(paths -> paths
                        // First match wins, so sign-out comes before the open /auth/** rule
                        .requestMatchers("/api/v1/auth/logout/**").authenticated()
                        .requestMatchers("/api/v1/auth/**").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        // Pending and rejected accounts may still see their own profile (agreement §2)
                        .requestMatchers(HttpMethod.GET, "/api/v1/users/me").authenticated()
                        .anyRequest().hasAuthority(CurrentUser.ACCOUNT_ACTIVE))
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(errors)
                        .accessDeniedHandler(errors))
                // Tokens travel only in the Authorization header: no cookies, no session, so nothing
                // a CSRF attack could use. Revisit if the refresh token moves to a cookie (Phase 6).
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .logout(logout -> logout.disable())
                .requestCache(cache -> cache.disable())
                .build();
    }

    /**
     * Knows no users. People sign in through {@code /auth/login} and then send a token; without
     * this bean Spring Boot would create a default user with a random password and print that
     * password in the log.
     */
    @Bean
    UserDetailsService noPasswordSignIn() {
        return username -> {
            throw new UsernameNotFoundException("Sign in through /api/v1/auth/login");
        };
    }
}
