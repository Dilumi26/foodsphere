package com.foodsphere.gateway.security;

import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * The addresses that need no access token (agreement §5): everything under {@code /api/v1/auth}
 * except sign-out, and the health check. Anything not listed here needs a token, so a new route is
 * protected until someone opens it on purpose.
 */
@Component
public class PublicPaths implements ServerWebExchangeMatcher {

    private final ServerWebExchangeMatcher open = ServerWebExchangeMatchers.pathMatchers(
            "/api/v1/auth/**", "/actuator/health", "/actuator/health/**");
    private final ServerWebExchangeMatcher signOut =
            ServerWebExchangeMatchers.pathMatchers("/api/v1/auth/logout/**");

    @Override
    public Mono<MatchResult> matches(ServerWebExchange exchange) {
        return signOut.matches(exchange)
                .flatMap(result -> result.isMatch() ? MatchResult.notMatch() : open.matches(exchange));
    }
}
