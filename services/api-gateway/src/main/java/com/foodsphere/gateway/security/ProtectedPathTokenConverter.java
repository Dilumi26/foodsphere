package com.foodsphere.gateway.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.web.server.authentication.ServerBearerTokenAuthenticationConverter;
import org.springframework.security.web.server.authentication.ServerAuthenticationConverter;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Reads the {@code Authorization: Bearer} token, but only on protected paths.
 *
 * <p>Spring Security normally checks any token it sees and answers 401 for a bad one, even on a
 * public path. An app whose access token has just expired could then not call
 * {@code /auth/refresh} if it still sent the old token along.
 */
@Component
public class ProtectedPathTokenConverter implements ServerAuthenticationConverter {

    private final PublicPaths publicPaths;
    private final ServerAuthenticationConverter bearerToken = new ServerBearerTokenAuthenticationConverter();

    public ProtectedPathTokenConverter(PublicPaths publicPaths) {
        this.publicPaths = publicPaths;
    }

    @Override
    public Mono<Authentication> convert(ServerWebExchange exchange) {
        return publicPaths.matches(exchange)
                .flatMap(result -> result.isMatch() ? Mono.empty() : bearerToken.convert(exchange));
    }
}
