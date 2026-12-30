package com.foodsphere.user.common;

import com.foodsphere.user.jwt.InvalidTokenException;
import com.foodsphere.user.jwt.JwtService;
import com.foodsphere.user.jwt.VerifiedToken;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Reads {@code Authorization: Bearer <token>} on every request and, if the token is valid, marks
 * the request as coming from that user (issue #38, ADR 0013).
 *
 * <p>The token is checked by {@link JwtService#verify}, the same code that checks it everywhere
 * else in user-service. The gateway checks it too, but a request that reaches this service another
 * way must not get in without one.
 *
 * <p>This filter never answers on its own. With no token or a bad one, the request simply stays
 * "not signed in": a protected address then gets {@code 401}, while a public one, such as
 * {@code /auth/refresh} called with an expired token, still works.
 *
 * <p>Not a Spring bean on purpose: Spring Boot would also register a bean filter for every request
 * outside the security rules, so it would run twice. {@link SecurityConfig} creates it.
 */
class AccessTokenFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(AccessTokenFilter.class);
    private static final String BEARER = "Bearer ";

    private final JwtService jwtService;

    AccessTokenFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        // "Bearer" may be written in any case (RFC 9110 §11.1)
        if (header != null && header.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            try {
                VerifiedToken token = jwtService.verify(header.substring(BEARER.length()).strip());
                signIn(new CurrentUser(token.userId(), token.role(), token.status()));
            } catch (InvalidTokenException ex) {
                // Only the reason, never the token: it could still be used by whoever reads the log
                log.debug("Invalid access token on {} {}: {}", request.getMethod(), request.getRequestURI(),
                        ex.getCause() == null ? "empty" : ex.getCause().getMessage());
            }
        }
        chain.doFilter(request, response);
    }

    private static void signIn(CurrentUser user) {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(user, null, user.authorities());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
    }
}
