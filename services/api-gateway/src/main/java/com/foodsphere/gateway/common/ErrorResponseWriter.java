package com.foodsphere.gateway.common;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

/**
 * Answers a request with the shared error JSON. Filters refuse a request before any controller
 * runs, so {@code @RestControllerAdvice} cannot do it for them.
 */
@Component
public class ErrorResponseWriter {

    private final JsonMapper json;
    private final Clock clock;

    public ErrorResponseWriter(JsonMapper json, Clock clock) {
        this.json = json;
        this.clock = clock;
    }

    public Mono<Void> write(ServerWebExchange exchange, HttpStatus status, String code, String message) {
        var error = new ApiError(status.value(), code, message,
                exchange.getRequest().getPath().value(), Instant.now(clock), List.of());

        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        return response.writeWith(Mono.fromSupplier(
                () -> response.bufferFactory().wrap(json.writeValueAsBytes(error))));
    }
}
