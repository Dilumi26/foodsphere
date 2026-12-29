package com.foodsphere.gateway.security;

import java.util.List;
import java.util.Locale;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Removes {@code X-User-*} headers a client sends, such as {@code X-User-Id} or {@code X-User-Role}.
 *
 * <p>Services take the user only from the verified token (agreement §5) and none reads these
 * headers. This is a second lock: if a service ever does by mistake, a client still cannot use it
 * to pretend to be someone else.
 */
@Component
public class IdentityHeaderFilter implements GlobalFilter, Ordered {

    private static final String PREFIX = "x-user-";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        List<String> claimed = exchange.getRequest().getHeaders().headerNames().stream()
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(PREFIX))
                .toList();
        if (claimed.isEmpty()) {
            return chain.filter(exchange);
        }
        var request = exchange.getRequest().mutate()
                .headers(headers -> claimed.forEach(headers::remove))
                .build();
        return chain.filter(exchange.mutate().request(request).build());
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
