package com.foodsphere.gateway.security;

import com.foodsphere.gateway.common.ErrorResponseWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * {@code 401 UNAUTHENTICATED} for a missing, expired or invalid token (agreement §6). All cases get
 * the same answer: the reason would help only someone trying out forged tokens, so it goes to the
 * debug log.
 */
@Component
public class UnauthenticatedEntryPoint implements ServerAuthenticationEntryPoint {

    private static final Logger log = LoggerFactory.getLogger(UnauthenticatedEntryPoint.class);

    private final ErrorResponseWriter errors;

    public UnauthenticatedEntryPoint(ErrorResponseWriter errors) {
        this.errors = errors;
    }

    @Override
    public Mono<Void> commence(ServerWebExchange exchange, AuthenticationException ex) {
        log.debug("401 on {}: {}", exchange.getRequest().getPath(), ex.getMessage());
        // HTTP requires a 401 to say how to authenticate (RFC 9110 §11.6.1)
        exchange.getResponse().getHeaders().set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        return errors.write(exchange, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Sign in to continue.");
    }
}
