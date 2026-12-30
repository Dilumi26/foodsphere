package com.foodsphere.gateway.security;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.time.Clock;
import java.util.Objects;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.savedrequest.NoOpServerRequestCache;

/**
 * The gateway's token check (issue #41, ADR 0013): every path except {@link PublicPaths} needs a
 * valid access token. The {@code Authorization} header is passed on unchanged, and each service
 * checks the token again and decides what the role may do.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebFluxSecurity
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfig {

    @Bean
    SecurityWebFilterChain security(ServerHttpSecurity http, PublicPaths publicPaths,
                                    ProtectedPathTokenConverter tokenConverter,
                                    UnauthenticatedEntryPoint unauthenticated) {
        return http
                .authorizeExchange(paths -> paths
                        .matchers(publicPaths).permitAll()
                        .anyExchange().authenticated())
                .oauth2ResourceServer(tokens -> tokens
                        .bearerTokenConverter(tokenConverter)
                        .authenticationEntryPoint(unauthenticated)
                        .jwt(jwt -> { }))   // uses the decoder below
                .exceptionHandling(errors -> errors.authenticationEntryPoint(unauthenticated))
                // No cookies and no session here, so there is nothing for a CSRF attack to use,
                // and no login page, basic auth or sign-out page either
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .requestCache(cache -> cache.requestCache(NoOpServerRequestCache.getInstance()))
                .build();
    }

    /** Checks the signature, then the expiry, issuer and user id. The same rules as user-service. */
    @Bean
    ReactiveJwtDecoder jwtDecoder(JwtProperties properties, Clock clock) {
        SecretKey key = new SecretKeySpec(properties.secret().getBytes(UTF_8), "HmacSHA256");
        // HS256 only: a token signed any other way, including "alg": "none", is refused
        var decoder = NimbusReactiveJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();

        var timestamps = new JwtTimestampValidator(properties.clockSkew());
        timestamps.setClock(clock);
        timestamps.setAllowEmptyExpiryClaim(false);
        timestamps.setAllowEmptyNotBeforeClaim(true);   // we never issue nbf
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                timestamps,
                new JwtIssuerValidator(properties.issuer()),
                new JwtClaimValidator<Object>(JwtClaimNames.SUB, Objects::nonNull)));
        return decoder;
    }
}
